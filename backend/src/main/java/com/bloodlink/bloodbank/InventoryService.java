package com.bloodlink.bloodbank;

import com.bloodlink.audit.AuditService;
import com.bloodlink.bloodbank.BankRepositories.BloodBankRepository;
import com.bloodlink.bloodbank.BankRepositories.BloodUnitRepository;
import com.bloodlink.bloodbank.BankRepositories.DonationRepository;
import com.bloodlink.bloodbank.BankRepositories.UnitTestResultRepository;
import com.bloodlink.bloodbank.dto.BankDtos.*;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.common.GeoUtils;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.donor.DonorService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Owns the blood-unit lifecycle. The request module reserves/releases/distributes
 * exclusively through this service — no other module touches BloodUnit state.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private static final Set<UnitTestResult.TestType> REQUIRED_SCREENS = EnumSet.of(
            UnitTestResult.TestType.HIV, UnitTestResult.TestType.HBV,
            UnitTestResult.TestType.HCV, UnitTestResult.TestType.SYPHILIS,
            UnitTestResult.TestType.MALARIA);

    private final BloodUnitRepository units;
    private final DonationRepository donations;
    private final UnitTestResultRepository testResults;
    private final BloodBankRepository bloodBanks;
    private final DonorService donorService;
    private final AuditService audit;

    // ------------------------------------------------------------ collection

    @Transactional
    public BloodUnit recordCollection(UUID bankId, UUID recordedBy, RecordCollectionRequest req) {
        if (units.existsByBloodBankIdAndUnitNumber(bankId, req.unitNumber())) {
            throw ApiException.duplicate("Unit number " + req.unitNumber() + " already exists for this bank");
        }
        // Cross-module call via service interface: updates last_donation_date cache
        // and returns the donor's verified group for the unit label.
        BloodGroup group = donorService.recordDonation(req.donorId(), req.donationDate());

        Donation donation = new Donation();
        donation.setDonorId(req.donorId());
        donation.setBloodBankId(bankId);
        donation.setCampId(req.campId());
        donation.setDonationDate(req.donationDate());
        donation.setComponent(req.component());
        donation.setVolumeMl(req.volumeMl());
        donation.setHemoglobinGDl(req.hemoglobinGDl());
        donation.setRecordedBy(recordedBy);
        donations.save(donation);

        BloodUnit unit = new BloodUnit();
        unit.setUnitNumber(req.unitNumber());
        unit.setDonationId(donation.getId());
        unit.setBloodBankId(bankId);
        unit.setBloodGroup(group);
        unit.setComponent(req.component());
        unit.setCollectedOn(req.donationDate());
        units.save(unit);
        unit.startTesting();   // collection desk hands straight to the lab in v1

        audit.record("UNIT_COLLECTED", "BloodUnit", unit.getId().toString(),
                null, Map.of("unitNumber", unit.getUnitNumber(), "group", group.code()));
        return unit;
    }

    // ------------------------------------------------------------ testing

    @Transactional
    public BloodUnit submitTestResults(UUID bankId, UUID testedBy, UUID unitId,
                                       SubmitTestResultsRequest req) {
        BloodUnit unit = ownedUnit(bankId, unitId);
        if (unit.getStatus() != UnitStatus.TESTING) {
            throw ApiException.illegalTransition("Unit " + unit.getUnitNumber() + " is not in testing");
        }

        Map<UnitTestResult.TestType, UnitTestResult.Result> submitted = new EnumMap<>(UnitTestResult.TestType.class);
        for (TestResultEntry entry : req.results()) {
            if (submitted.put(entry.testType(), entry.result()) != null) {
                throw ApiException.businessRule("Duplicate test type: " + entry.testType());
            }
            UnitTestResult result = new UnitTestResult();
            result.setUnitId(unitId);
            result.setTestType(entry.testType());
            result.setResult(entry.result());
            result.setTestedBy(testedBy);
            testResults.save(result);
        }

        boolean anyFail = submitted.containsValue(UnitTestResult.Result.FAIL);
        boolean allRequiredPassed = REQUIRED_SCREENS.stream()
                .allMatch(t -> submitted.get(t) == UnitTestResult.Result.PASS);

        if (anyFail) {
            String failed = submitted.entrySet().stream()
                    .filter(e -> e.getValue() == UnitTestResult.Result.FAIL)
                    .map(e -> e.getKey().name())
                    .collect(Collectors.joining(", "));
            unit.discard("Failed screening: " + failed);
            audit.record("UNIT_DISCARDED", "BloodUnit", unitId.toString(),
                    Map.of("status", "TESTING"), Map.of("status", "DISCARDED", "reason", failed));
        } else if (allRequiredPassed) {
            unit.clearForInventory();
            audit.record("UNIT_CLEARED", "BloodUnit", unitId.toString(),
                    Map.of("status", "TESTING"),
                    Map.of("status", "AVAILABLE", "expiryDate", unit.getExpiryDate().toString()));
        } else {
            throw ApiException.businessRule(
                    "All required screens must be submitted together: " + REQUIRED_SCREENS);
        }
        return unit;
    }

    // ------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public Page<BloodUnit> searchInventory(UUID bankId, BloodGroup group, BloodComponent component,
                                           UnitStatus status, Pageable pageable) {
        return units.searchInventory(bankId, group, component, status, pageable);
    }

    @Transactional(readOnly = true)
    public InventorySummaryResponse summary(UUID bankId) {
        Map<String, Map<String, Long>> byGroup = new TreeMap<>();
        for (var row : units.summarize(bankId)) {
            byGroup.computeIfAbsent(row.getBloodGroup().code(), g -> new TreeMap<>())
                    .merge(row.getStatus().name(), row.getUnits(), Long::sum);
        }
        long expiring = units.searchInventory(bankId, null, null, UnitStatus.AVAILABLE, Pageable.unpaged())
                .stream()
                .filter(u -> u.getExpiryDate() != null
                        && !u.getExpiryDate().isAfter(LocalDate.now().plusDays(7)))
                .count();
        return new InventorySummaryResponse(byGroup, expiring);
    }

    @Transactional(readOnly = true)
    public List<AvailabilityEntry> availability(BloodGroup group, BloodComponent component,
                                                Double lat, Double lng) {
        Map<UUID, BloodBank> banks = bloodBanks.findAll().stream()
                .collect(Collectors.toMap(BloodBank::getId, b -> b));
        return units.aggregateAvailability(group, component).stream()
                .map(row -> {
                    BloodBank bank = banks.get(row.getBankId());
                    Double distance = (lat != null && lng != null && bank != null
                            && bank.getLatitude() != null && bank.getLongitude() != null)
                            ? Math.round(GeoUtils.distanceKm(lat, lng,
                                    bank.getLatitude(), bank.getLongitude()) * 10) / 10.0
                            : null;
                    return new AvailabilityEntry(row.getBankId(),
                            bank == null ? "Unknown" : bank.getName(),
                            bank == null ? null : bank.getCity(),
                            distance, row.getBloodGroup(), row.getComponent(), row.getUnits());
                })
                .sorted(Comparator.comparing(e -> e.distanceKm() == null ? Double.MAX_VALUE : e.distanceKm()))
                .toList();
    }

    // ------------------------------------------------ reservation primitives (request module)

    /**
     * Reserve specific units for a request. Optimistic-lock conflicts surface as
     * OptimisticLockingFailureException → 409 UNIT_CONFLICT (GlobalExceptionHandler);
     * the partial-unique DB index is the final guard below this.
     */
    @Transactional
    public List<BloodUnit> reserveUnits(UUID bankId, List<UUID> unitIds,
                                        BloodGroup requestGroup, BloodComponent component) {
        List<BloodUnit> found = units.findByIdInAndBloodBankId(unitIds, bankId);
        if (found.size() != unitIds.size()) {
            throw ApiException.notFound("One or more units");
        }
        for (BloodUnit unit : found) {
            if (unit.getComponent() != component) {
                throw ApiException.businessRule("Unit " + unit.getUnitNumber()
                        + " is " + unit.getComponent() + ", request needs " + component);
            }
            if (!unit.getBloodGroup().canDonateTo(requestGroup)) {
                throw ApiException.businessRule("Unit " + unit.getUnitNumber() + " ("
                        + unit.getBloodGroup().code() + ") is not compatible with " + requestGroup.code());
            }
            unit.reserve();
        }
        return found;
    }

    @Transactional
    public void releaseUnits(List<UUID> unitIds) {
        units.findAllById(unitIds).forEach(BloodUnit::releaseReservation);
    }

    @Transactional
    public List<BloodUnit> distributeUnits(UUID bankId, List<UUID> unitIds) {
        List<BloodUnit> found = units.findByIdInAndBloodBankId(unitIds, bankId);
        if (found.size() != unitIds.size()) {
            throw ApiException.notFound("One or more units");
        }
        found.forEach(BloodUnit::distribute);
        return found;
    }

    @Transactional
    public BloodUnit discardUnit(UUID bankId, UUID unitId, String reason) {
        BloodUnit unit = ownedUnit(bankId, unitId);
        Map<String, Object> before = Map.of("status", unit.getStatus().name());
        unit.discard(reason);
        audit.record("UNIT_DISCARDED", "BloodUnit", unitId.toString(),
                before, Map.of("status", "DISCARDED", "reason", reason));
        return unit;
    }

    private BloodUnit ownedUnit(UUID bankId, UUID unitId) {
        // Tenant scoping by query, not by post-check: a foreign unit is a plain 404.
        return units.findByIdAndBloodBankId(unitId, bankId)
                .orElseThrow(() -> ApiException.notFound("Unit"));
    }
}
