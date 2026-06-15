package com.bloodlink.donor;

import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.donor.dto.DonorDtos.DonorMeResponse;
import com.bloodlink.donor.dto.DonorDtos.EligibilityResponse;
import com.bloodlink.donor.dto.DonorDtos.UpdateDonorMeRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/donors")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DONOR')")
@Tag(name = "donor", description = "Donor self-service: profile, eligibility")
public class DonorController {

    private final DonorService donorService;
    private final EligibilityService eligibilityService;

    @GetMapping("/me")
    public DonorMeResponse me(@AuthenticationPrincipal AuthPrincipal principal) {
        return DonorMeResponse.from(donorService.getByUserId(principal.userId()));
    }

    @PutMapping("/me")
    public DonorMeResponse updateMe(@AuthenticationPrincipal AuthPrincipal principal,
                                    @Valid @RequestBody UpdateDonorMeRequest request) {
        return DonorMeResponse.from(donorService.updateOwnProfile(principal.userId(), request));
    }

    @GetMapping("/me/eligibility")
    public EligibilityResponse eligibility(@AuthenticationPrincipal AuthPrincipal principal) {
        Donor donor = donorService.getByUserId(principal.userId());
        return EligibilityResponse.from(eligibilityService.evaluate(donor, LocalDate.now()));
    }
}
