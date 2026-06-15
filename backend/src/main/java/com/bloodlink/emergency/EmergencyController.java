package com.bloodlink.emergency;

import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.common.Enums.AlertResponse;
import com.bloodlink.common.web.PageResponse;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.emergency.EmergencyService.MatchedDonor;
import com.bloodlink.emergency.EmergencyService.MatchResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "emergency", description = "Donor matching, alert waves, donor responses")
public class EmergencyController {

    private final EmergencyService emergencyService;
    private final DonorRepository donors;
    private final UserRepository users;
    private final DonorAlertRepository alerts;

    // ------------------------------------------------------------ operator side

    public record MatchRequest(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
            @DecimalMin("1") @DecimalMax("200") Double radiusKm,
            @Min(1) @Max(100) Integer limit
    ) {}

    @PostMapping("/emergency/{requestId}/match")
    @PreAuthorize("hasAnyRole('EMERGENCY_OPERATOR','BLOOD_BANK_ADMIN','HOSPITAL_ADMIN')")
    @Operation(summary = "Rank candidate donors for an emergency request with score breakdowns")
    public MatchResult match(@PathVariable UUID requestId, @Valid @RequestBody MatchRequest req) {
        MatchResult result = emergencyService.match(requestId, req.lat(), req.lng(),
                req.radiusKm(), req.limit() == null ? 20 : req.limit());
        // Resolve display names here (first name + last initial) — the service stays
        // free of user-table joins and the DTO stays free of contact details.
        List<MatchedDonor> withNames = result.donors().stream().map(m -> {
            String name = donors.findById(m.donorId())
                    .flatMap(d -> users.findById(d.getUserId()))
                    .map(u -> displayName(u.getFullName()))
                    .orElse("Donor");
            return new MatchedDonor(m.donorId(), name, m.bloodGroup(), m.distanceKm(),
                    m.daysSinceLastDonation(), m.historicalResponseRate(),
                    m.predictedResponseProb(), m.totalScore(), m.factors());
        }).toList();
        return new MatchResult(result.degraded(), withNames);
    }

    public record SendWaveRequest(@NotEmpty @Size(max = 100) List<UUID> donorIds) {}

    public record AlertSummary(UUID alertId, UUID donorId, int wave, AlertResponse response,
                               Instant sentAt, Instant respondedAt) {
        static AlertSummary from(DonorAlert a) {
            return new AlertSummary(a.getId(), a.getDonorId(), a.getWave(), a.getResponse(),
                    a.getSentAt(), a.getRespondedAt());
        }
    }

    @PostMapping("/emergency/{requestId}/alert-waves")
    @PreAuthorize("hasRole('EMERGENCY_OPERATOR')")
    public List<AlertSummary> sendWave(@AuthenticationPrincipal AuthPrincipal principal,
                                       @PathVariable UUID requestId,
                                       @Valid @RequestBody SendWaveRequest req) {
        return emergencyService.sendWave(requestId, req.donorIds(), principal.userId()).stream()
                .map(AlertSummary::from).toList();
    }

    @GetMapping("/emergency/{requestId}/alerts")
    @PreAuthorize("hasAnyRole('EMERGENCY_OPERATOR','SUPER_ADMIN')")
    public List<AlertSummary> alertsForRequest(@PathVariable UUID requestId) {
        return emergencyService.alertsForRequest(requestId).stream()
                .map(AlertSummary::from).toList();
    }

    // ------------------------------------------------------------ donor side

    public record DonorAlertView(UUID alertId, AlertResponse response, Instant sentAt) {
        static DonorAlertView from(DonorAlert a) {
            return new DonorAlertView(a.getId(), a.getResponse(), a.getSentAt());
        }
    }

    @GetMapping("/donors/me/alerts")
    @PreAuthorize("hasRole('DONOR')")
    public PageResponse<DonorAlertView> myAlerts(@AuthenticationPrincipal AuthPrincipal principal,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        UUID donorId = donors.findByUserId(principal.userId())
                .orElseThrow(() -> com.bloodlink.common.error.ApiException.notFound("Donor profile"))
                .getId();
        return PageResponse.from(
                alerts.findByDonorIdOrderBySentAtDesc(donorId, PageRequest.of(page, Math.min(size, 100))),
                DonorAlertView::from);
    }

    public record RespondRequest(
            @NotNull @Pattern(regexp = "ACCEPTED|DECLINED") String response,
            @Size(max = 300) String declineReason
    ) {}

    @PostMapping("/donors/me/alerts/{alertId}/respond")
    @PreAuthorize("hasRole('DONOR')")
    public DonorAlertView respond(@AuthenticationPrincipal AuthPrincipal principal,
                                  @PathVariable UUID alertId,
                                  @Valid @RequestBody RespondRequest req) {
        return DonorAlertView.from(emergencyService.respond(alertId, principal.userId(),
                "ACCEPTED".equals(req.response()), req.declineReason()));
    }

    private String displayName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        return parts.length == 1 ? parts[0]
                : parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}
