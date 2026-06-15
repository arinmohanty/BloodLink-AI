package com.bloodlink.publicapi;

import com.bloodlink.bloodbank.BankRepositories.BloodUnitRepository;
import com.bloodlink.bloodbank.BankRepositories.CampRepository;
import com.bloodlink.bloodbank.BankRepositories.HospitalRepository;
import com.bloodlink.bloodbank.DonationCamp;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.donor.Donor;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.donor.EligibilityService;
import com.bloodlink.request.RequestService;
import com.bloodlink.request.dto.RequestDtos.PublicEmergencyRequest;
import com.bloodlink.request.dto.RequestDtos.PublicTrackingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Unauthenticated endpoints for the public website. All are rate-limited by
 * RateLimitFilter; responses contain no personal data.
 */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
@Tag(name = "public", description = "Landing stats, eligibility checker, compatibility, emergency intake")
public class PublicController {

    private final DonorRepository donors;
    private final BloodUnitRepository units;
    private final HospitalRepository hospitals;
    private final CampRepository camps;
    private final EligibilityService eligibility;
    private final RequestService requestService;

    // ------------------------------------------------------------ landing stats (60 s cache)

    public record PublicStats(long donors, long unitsAvailable, long hospitals, Instant asOf) {}

    private record CachedStats(PublicStats stats, long atMillis) {}

    private final AtomicReference<CachedStats> statsCache = new AtomicReference<>();

    @GetMapping("/stats")
    public PublicStats stats() {
        CachedStats cached = statsCache.get();
        if (cached != null && System.currentTimeMillis() - cached.atMillis() < 60_000) {
            return cached.stats();
        }
        PublicStats fresh = new PublicStats(
                donors.countByAlertConsentTrueAndPermanentDeferralFalse(),
                units.countByStatus(UnitStatus.AVAILABLE),
                hospitals.count(),
                Instant.now());
        statsCache.set(new CachedStats(fresh, System.currentTimeMillis()));
        return fresh;
    }

    // ------------------------------------------------------------ eligibility quiz

    public record EligibilityQuiz(
            @NotNull @Min(16) @Max(100) Integer age,
            @NotNull @Min(30) @Max(250) Integer weightKg,
            LocalDate lastDonationDate,
            @NotNull Boolean feelingHealthyToday,
            @NotNull Boolean recentTattooOrPiercing3Months,
            @NotNull Boolean recentMajorSurgery6Months
    ) {}

    @PostMapping("/eligibility-check")
    @Operation(summary = "Anonymous eligibility guidance — same rule engine as the donor portal")
    public Map<String, Object> eligibilityCheck(@Valid @RequestBody EligibilityQuiz quiz) {
        // Build a transient donor so the shared rule engine evaluates the core rules…
        Donor probe = new Donor();
        probe.setDateOfBirth(LocalDate.now().minusYears(quiz.age()));
        probe.setWeightKg(quiz.weightKg().doubleValue());
        probe.setLastDonationDate(quiz.lastDonationDate());
        probe.setGender("OTHER");
        var result = eligibility.evaluate(probe, LocalDate.now());

        // …then layer the quiz-only screens on top.
        var reasons = new java.util.ArrayList<>(result.reasons());
        String verdict = result.verdict().name();
        if (!quiz.feelingHealthyToday()) {
            verdict = "TEMPORARILY_DEFERRED";
            reasons.add("Donate only when you feel fully healthy");
        }
        if (quiz.recentTattooOrPiercing3Months()) {
            verdict = "TEMPORARILY_DEFERRED";
            reasons.add("Wait 3 months after a tattoo or piercing");
        }
        if (quiz.recentMajorSurgery6Months()) {
            verdict = "CONSULT_STAFF";
            reasons.add("Recent surgery requires medical assessment");
        }
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("verdict", verdict);
        body.put("nextEligibleDate", result.nextEligibleDate());   // nullable — LinkedHashMap, not Map.of
        body.put("reasons", reasons);
        body.put("disclaimer", "Guidance only — final screening always happens at the blood bank.");
        return body;
    }

    // ------------------------------------------------------------ compatibility

    @GetMapping("/compatibility")
    public Map<String, List<String>> compatibility() {
        Map<BloodGroup, List<String>> matrix = new EnumMap<>(BloodGroup.class);
        for (BloodGroup recipient : BloodGroup.values()) {
            matrix.put(recipient, recipient.compatibleDonors().stream()
                    .map(BloodGroup::code).toList());
        }
        Map<String, List<String>> byCode = new java.util.LinkedHashMap<>();
        matrix.forEach((g, list) -> byCode.put(g.code(), list));
        return byCode;
    }

    // ------------------------------------------------------------ emergency intake + tracking

    @PostMapping("/emergency-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Public emergency request — returns a tracking code; operators are notified")
    public Map<String, String> createEmergency(@Valid @RequestBody PublicEmergencyRequest request) {
        var created = requestService.createPublic(request);
        return Map.of("trackingCode", created.getTrackingCode(),
                "message", "Request received. An emergency operator has been notified. "
                        + "Track status with your code.");
    }

    @GetMapping("/requests/{trackingCode}")
    public PublicTrackingResponse track(@PathVariable @Size(min = 6, max = 12) String trackingCode) {
        return PublicTrackingResponse.from(requestService.byTrackingCode(trackingCode));
    }

    // ------------------------------------------------------------ camps

    public record PublicCamp(String name, String venue, String city, String district,
                             Instant startsAt, Instant endsAt) {}

    @GetMapping("/camps")
    public List<PublicCamp> upcomingCamps(@RequestParam(required = false) String city) {
        return camps.findByStatusAndStartsAtAfter(DonationCamp.CampStatus.PUBLISHED, Instant.now())
                .stream()
                .filter(c -> city == null || c.getCity().equalsIgnoreCase(city))
                .limit(50)
                .map(c -> new PublicCamp(c.getName(), c.getVenue(), c.getCity(),
                        c.getDistrict(), c.getStartsAt(), c.getEndsAt()))
                .toList();
    }
}
