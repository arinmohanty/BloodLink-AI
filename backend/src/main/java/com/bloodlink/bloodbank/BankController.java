package com.bloodlink.bloodbank;

import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.bloodbank.BankRepositories.CampRepository;
import com.bloodlink.bloodbank.dto.BankDtos.*;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.web.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Blood-bank operations. Every method derives the tenant from the JWT principal —
 * the bank id is never accepted from the request (tenant isolation, architecture §7).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@PreAuthorize("hasRole('BLOOD_BANK_ADMIN')")
@Tag(name = "blood-bank", description = "Collection, testing, inventory, camps")
public class BankController {

    private final InventoryService inventoryService;
    private final CampRepository camps;

    private static UUID tenant(AuthPrincipal principal) {
        if (principal.tenantId() == null) {
            throw ApiException.businessRule("User is not linked to a blood bank");
        }
        return principal.tenantId();
    }

    // ------------------------------------------------------------ collection & testing

    @PostMapping("/collections")
    @ResponseStatus(HttpStatus.CREATED)
    public UnitResponse recordCollection(@AuthenticationPrincipal AuthPrincipal principal,
                                         @Valid @RequestBody RecordCollectionRequest request) {
        return UnitResponse.from(
                inventoryService.recordCollection(tenant(principal), principal.userId(), request));
    }

    @PostMapping("/units/{unitId}/test-results")
    public UnitResponse submitTestResults(@AuthenticationPrincipal AuthPrincipal principal,
                                          @PathVariable UUID unitId,
                                          @Valid @RequestBody SubmitTestResultsRequest request) {
        return UnitResponse.from(
                inventoryService.submitTestResults(tenant(principal), principal.userId(), unitId, request));
    }

    // ------------------------------------------------------------ inventory

    @GetMapping("/units")
    public PageResponse<UnitResponse> inventory(@AuthenticationPrincipal AuthPrincipal principal,
                                                @RequestParam(required = false) BloodGroup group,
                                                @RequestParam(required = false) BloodComponent component,
                                                @RequestParam(required = false) UnitStatus status,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return PageResponse.from(
                inventoryService.searchInventory(tenant(principal), group, component, status,
                        PageRequest.of(page, Math.min(size, 100))),
                UnitResponse::from);
    }

    @PostMapping("/units/{unitId}/discard")
    public UnitResponse discard(@AuthenticationPrincipal AuthPrincipal principal,
                                @PathVariable UUID unitId,
                                @Valid @RequestBody DiscardUnitRequest request) {
        return UnitResponse.from(inventoryService.discardUnit(tenant(principal), unitId, request.reason()));
    }

    @GetMapping("/inventory/summary")
    public InventorySummaryResponse summary(@AuthenticationPrincipal AuthPrincipal principal) {
        return inventoryService.summary(tenant(principal));
    }

    /** Cross-bank aggregate view for hospitals and operators. */
    @GetMapping("/inventory/availability")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','EMERGENCY_OPERATOR','SUPER_ADMIN')")
    public List<AvailabilityEntry> availability(@RequestParam(required = false) BloodGroup group,
                                                @RequestParam(required = false) BloodComponent component,
                                                @RequestParam(required = false) Double lat,
                                                @RequestParam(required = false) Double lng) {
        return inventoryService.availability(group, component, lat, lng);
    }

    // ------------------------------------------------------------ camps

    @PostMapping("/camps")
    @ResponseStatus(HttpStatus.CREATED)
    public CampResponse createCamp(@AuthenticationPrincipal AuthPrincipal principal,
                                   @Valid @RequestBody CreateCampRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw ApiException.businessRule("Camp end must be after start");
        }
        DonationCamp camp = new DonationCamp();
        camp.setBloodBankId(tenant(principal));
        camp.setName(request.name());
        camp.setVenue(request.venue());
        camp.setCity(request.city());
        camp.setDistrict(request.district());
        camp.setLatitude(request.latitude());
        camp.setLongitude(request.longitude());
        camp.setStartsAt(request.startsAt());
        camp.setEndsAt(request.endsAt());
        camp.setCapacity(request.capacity());
        return CampResponse.from(camps.save(camp), null);
    }

    @PostMapping("/camps/{campId}/publish")
    public CampResponse publishCamp(@AuthenticationPrincipal AuthPrincipal principal,
                                    @PathVariable UUID campId) {
        DonationCamp camp = camps.findById(campId)
                .filter(c -> c.getBloodBankId().equals(tenant(principal)))
                .orElseThrow(() -> ApiException.notFound("Camp"));
        if (camp.getStatus() != DonationCamp.CampStatus.DRAFT) {
            throw ApiException.illegalTransition("Only draft camps can be published");
        }
        camp.setStatus(DonationCamp.CampStatus.PUBLISHED);
        return CampResponse.from(camps.save(camp), null);
    }

    @GetMapping("/camps")
    public PageResponse<CampResponse> listCamps(@AuthenticationPrincipal AuthPrincipal principal,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return PageResponse.from(
                camps.findByBloodBankIdOrderByStartsAtDesc(tenant(principal),
                        PageRequest.of(page, Math.min(size, 100))),
                c -> CampResponse.from(c, null));
    }
}
