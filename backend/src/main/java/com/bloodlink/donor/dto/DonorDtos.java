package com.bloodlink.donor.dto;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.donor.Donor;
import com.bloodlink.donor.EligibilityService.EligibilityResult;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

public final class DonorDtos {

    private DonorDtos() {}

    /** Donor's own profile view. */
    public record DonorMeResponse(
            UUID donorId,
            BloodGroup bloodGroup,
            boolean bloodGroupVerified,
            LocalDate dateOfBirth,
            String gender,
            Double weightKg,
            String addressLine,
            String city,
            String district,
            String state,
            String pincode,
            Double latitude,
            Double longitude,
            LocalDate lastDonationDate,
            boolean alertConsent,
            int alertRadiusKm
    ) {
        public static DonorMeResponse from(Donor d) {
            return new DonorMeResponse(d.getId(), d.getBloodGroup(), d.isBloodGroupVerified(),
                    d.getDateOfBirth(), d.getGender(), d.getWeightKg(), d.getAddressLine(),
                    d.getCity(), d.getDistrict(), d.getState(), d.getPincode(),
                    d.getLatitude(), d.getLongitude(), d.getLastDonationDate(),
                    d.isAlertConsent(), d.getAlertRadiusKm());
        }
    }

    /**
     * Donor-editable fields only. Deliberately absent: bloodGroup, lastDonationDate,
     * deferral fields — those change exclusively through blood-bank workflows (US-3.2).
     */
    public record UpdateDonorMeRequest(
            @DecimalMin("30") @DecimalMax("250") Double weightKg,
            @Size(max = 300) String addressLine,
            @Size(max = 100) String city,
            @Size(max = 100) String district,
            @Size(max = 100) String state,
            @Size(max = 10) String pincode,
            @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @DecimalMin("-180") @DecimalMax("180") Double longitude,
            Boolean alertConsent,
            @Min(1) @Max(200) Integer alertRadiusKm
    ) {}

    public record EligibilityResponse(
            String verdict,
            LocalDate nextEligibleDate,
            java.util.List<String> reasons
    ) {
        public static EligibilityResponse from(EligibilityResult r) {
            return new EligibilityResponse(r.verdict().name(), r.nextEligibleDate(), r.reasons());
        }
    }
}
