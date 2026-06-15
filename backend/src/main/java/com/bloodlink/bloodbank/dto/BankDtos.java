package com.bloodlink.bloodbank.dto;

import com.bloodlink.bloodbank.BloodUnit;
import com.bloodlink.bloodbank.DonationCamp;
import com.bloodlink.bloodbank.UnitTestResult;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.UnitStatus;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BankDtos {

    private BankDtos() {}

    public record RecordCollectionRequest(
            @NotNull UUID donorId,
            UUID campId,
            @NotBlank @Size(max = 50) String unitNumber,
            @NotNull BloodComponent component,
            @Min(100) @Max(600) int volumeMl,
            @DecimalMin("5.0") @DecimalMax("25.0") Double hemoglobinGDl,
            @NotNull @PastOrPresent LocalDate donationDate
    ) {}

    public record TestResultEntry(
            @NotNull UnitTestResult.TestType testType,
            @NotNull UnitTestResult.Result result
    ) {}

    public record SubmitTestResultsRequest(
            @NotEmpty @Size(max = 10) List<TestResultEntry> results
    ) {}

    public record DiscardUnitRequest(@NotBlank @Size(max = 300) String reason) {}

    public record UnitResponse(
            UUID id,
            String unitNumber,
            BloodGroup bloodGroup,
            BloodComponent component,
            UnitStatus status,
            LocalDate collectedOn,
            LocalDate expiryDate,
            String discardReason
    ) {
        public static UnitResponse from(BloodUnit u) {
            return new UnitResponse(u.getId(), u.getUnitNumber(), u.getBloodGroup(),
                    u.getComponent(), u.getStatus(), u.getCollectedOn(), u.getExpiryDate(),
                    u.getDiscardReason());
        }
    }

    /** Per-group counts keyed by unit status, plus expiring-soon flag data. */
    public record InventorySummaryResponse(
            Map<String, Map<String, Long>> countsByGroupAndStatus,
            long expiringWithin7Days
    ) {}

    public record AvailabilityEntry(
            UUID bloodBankId,
            String bloodBankName,
            String city,
            Double distanceKm,
            BloodGroup bloodGroup,
            BloodComponent component,
            long availableUnits
    ) {}

    public record CreateCampRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 300) String venue,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 100) String district,
            Double latitude,
            Double longitude,
            @NotNull @Future Instant startsAt,
            @NotNull @Future Instant endsAt,
            @Min(1) Integer capacity
    ) {}

    public record CampResponse(
            UUID id, String name, String venue, String city, String district,
            Instant startsAt, Instant endsAt, Integer capacity, String status,
            Double distanceKm
    ) {
        public static CampResponse from(DonationCamp c, Double distanceKm) {
            return new CampResponse(c.getId(), c.getName(), c.getVenue(), c.getCity(),
                    c.getDistrict(), c.getStartsAt(), c.getEndsAt(), c.getCapacity(),
                    c.getStatus().name(), distanceKm);
        }
    }
}
