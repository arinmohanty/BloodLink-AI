package com.bloodlink.emergency;

import com.bloodlink.ai.AiClient;
import com.bloodlink.ai.dto.AiDtos.ResponseBatchItem;
import com.bloodlink.ai.dto.AiDtos.ResponseBatchRequest;
import com.bloodlink.ai.dto.AiDtos.ResponseBatchResponse;
import com.bloodlink.audit.AuditService;
import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.AlertResponse;
import com.bloodlink.common.GeoUtils;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.donor.Donor;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.notification.Notification;
import com.bloodlink.notification.NotificationOutbox;
import com.bloodlink.notification.NotificationService;
import com.bloodlink.request.BloodRequest;
import com.bloodlink.request.RequestService;
import com.bloodlink.ws.WsPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Emergency donor matching and alert-wave orchestration.
 *
 * v1 ranks with a transparent rule-based score (the exact factor model AI-1
 * formalizes); Phase 6 swaps the scoring call for the AI service behind the same
 * interface, with this implementation remaining as the degraded-mode fallback —
 * the architecture's "platform works without AI" guarantee (AD-3).
 */
@Service
@RequiredArgsConstructor
public class EmergencyService {

    // Factor weights (documented in match results so operators see the why).
    private static final double W_DISTANCE = 0.40;
    private static final double W_RECENCY = 0.25;
    private static final double W_RESPONSE_RATE = 0.25;
    private static final double W_EXACT_MATCH = 0.10;
    private static final double DEFAULT_SEARCH_RADIUS_KM = 50;

    private final DonorRepository donors;
    private final DonorAlertRepository alerts;
    private final RequestService requestService;
    private final NotificationService notifications;
    private final AuditService audit;
    private final WsPublisher ws;
    private final AiClient aiClient;

    public record ScoreFactor(String name, double weight, double normalized, String detail) {}

    public record MatchedDonor(
            UUID donorId,
            String displayName,        // resolved by controller; privacy: no contact fields ever
            BloodGroup bloodGroup,
            double distanceKm,
            Integer daysSinceLastDonation,
            double historicalResponseRate,
            Double predictedResponseProb,   // null until AI-4 (Phase 6)
            double totalScore,
            List<ScoreFactor> factors
    ) {}

    public record MatchResult(boolean degraded, List<MatchedDonor> donors) {}

    // ------------------------------------------------------------ matching

    @Transactional(readOnly = true)
    public MatchResult match(UUID requestId, double lat, double lng, Double radiusKm, int limit) {
        BloodRequest request = requestService.get(requestId);
        double radius = radiusKm == null ? DEFAULT_SEARCH_RADIUS_KM : radiusKm;
        LocalDate today = LocalDate.now();

        List<BloodGroup> compatible = request.getBloodGroup().compatibleDonors();
        double[] box = GeoUtils.boundingBox(lat, lng, radius);
        List<Donor> pool = donors.findMatchingPool(compatible, today,
                today.minusDays(90), box[0], box[1], box[2], box[3]);

        Map<UUID, double[]> stats = alerts.responseStats(
                        pool.stream().map(Donor::getId).toList()).stream()
                .collect(Collectors.toMap(DonorAlertRepository.ResponseStats::getDonorId,
                        s -> new double[]{s.getAccepted(), s.getTotal()}));

        // AI-4 enrichment: ask the AI service for response probabilities. If it's
        // down/slow the circuit breaker returns empty and we rank rule-only —
        // the platform never blocks on AI (AD-3). degraded reflects which path ran.
        Map<UUID, Double> aiProbabilities = fetchResponseProbabilities(pool, lat, lng, today, stats);
        boolean degraded = aiProbabilities.isEmpty();

        List<MatchedDonor> ranked = pool.stream()
                .map(d -> score(d, request.getBloodGroup(), lat, lng, radius, today,
                        stats.get(d.getId()), aiProbabilities.get(d.getId())))
                .filter(m -> m.distanceKm() <= radius)
                .sorted(Comparator.comparingDouble(MatchedDonor::totalScore).reversed())
                .limit(limit)
                .toList();

        return new MatchResult(degraded, ranked);
    }

    /** Calls AI-4 (batch) for the candidate pool; empty map ⇒ AI unavailable ⇒ rule-only ranking. */
    private Map<UUID, Double> fetchResponseProbabilities(List<Donor> pool, double lat, double lng,
                                                         LocalDate today, Map<UUID, double[]> stats) {
        if (pool.isEmpty()) {
            return Map.of();
        }
        List<ResponseBatchItem> items = pool.stream().map(d -> {
            double distance = GeoUtils.distanceKm(lat, lng, d.getLatitude(), d.getLongitude());
            Integer daysSince = d.getLastDonationDate() == null ? null
                    : (int) ChronoUnit.DAYS.between(d.getLastDonationDate(), today);
            double[] s = stats.get(d.getId());
            // engagement_score ≈ historical response rate (the dominant signal AI-4
            // learned); prior_donations approximated by alerts answered.
            double engagement = s == null ? 0.5 : (s[0] + 1) / (s[1] + 2);
            int priorDonations = s == null ? 0 : (int) s[0];
            return new ResponseBatchItem(d.getId().toString(), distance, daysSince, priorDonations, engagement);
        }).toList();

        return aiClient.predictResponses(new ResponseBatchRequest(items))
                .map(ResponseBatchResponse::results)
                .map(results -> results.stream().collect(Collectors.toMap(
                        r -> UUID.fromString(r.donorId()), r -> r.probability())))
                .orElseGet(Map::of);
    }

    private MatchedDonor score(Donor donor, BloodGroup requestedGroup,
                               double lat, double lng, double radius,
                               LocalDate today, double[] responseStats, Double aiProbability) {
        double distance = GeoUtils.distanceKm(lat, lng, donor.getLatitude(), donor.getLongitude());
        double distanceScore = Math.max(0, 1 - distance / radius);

        Integer daysSince = donor.getLastDonationDate() == null ? null
                : (int) ChronoUnit.DAYS.between(donor.getLastDonationDate(), today);
        // Recovery is complete by ~180 days; never-donated gets a neutral 0.7
        // (unknown reliability, but fully rested).
        double recencyScore = daysSince == null ? 0.7 : Math.min(1.0, daysSince / 180.0);

        double accepted = responseStats == null ? 0 : responseStats[0];
        double total = responseStats == null ? 0 : responseStats[1];
        // Laplace smoothing so new donors aren't pinned to 0 or 1 by tiny samples.
        double responseRate = (accepted + 1) / (total + 2);

        // When AI-4 is available its probability replaces the historical-rate term
        // (richer signal); otherwise we fall back to the smoothed rate.
        double responseTerm = aiProbability != null ? aiProbability : responseRate;

        double exactMatch = donor.getBloodGroup() == requestedGroup ? 1.0 : 0.0;

        double totalScore = W_DISTANCE * distanceScore
                + W_RECENCY * recencyScore
                + W_RESPONSE_RATE * responseTerm
                + W_EXACT_MATCH * exactMatch;

        List<ScoreFactor> factors = List.of(
                new ScoreFactor("distance", W_DISTANCE, round(distanceScore),
                        round(distance) + " km away"),
                new ScoreFactor("recency", W_RECENCY, round(recencyScore),
                        daysSince == null ? "never donated" : daysSince + " days since last donation"),
                new ScoreFactor("response", W_RESPONSE_RATE, round(responseTerm),
                        aiProbability != null
                                ? "AI response probability " + Math.round(aiProbability * 100) + "%"
                                : (int) accepted + "/" + (int) total + " past alerts accepted"),
                new ScoreFactor("exactMatch", W_EXACT_MATCH, exactMatch,
                        donor.getBloodGroup().code() + " vs requested " + requestedGroup.code()));

        return new MatchedDonor(donor.getId(), null, donor.getBloodGroup(),
                round(distance), daysSince, round(responseRate), aiProbability,
                round(totalScore), factors);
    }

    private double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    // ------------------------------------------------------------ alert waves

    @Transactional
    public List<DonorAlert> sendWave(UUID requestId, List<UUID> donorIds, UUID actor) {
        BloodRequest request = requestService.get(requestId);
        int wave = alerts.maxWave(requestId) + 1;
        List<DonorAlert> sent = new ArrayList<>();

        for (UUID donorId : donorIds) {
            if (alerts.existsByRequestIdAndDonorId(requestId, donorId)) {
                continue;   // a donor is alerted at most once per request
            }
            Donor donor = donors.findById(donorId)
                    .orElseThrow(() -> ApiException.notFound("Donor"));

            DonorAlert alert = new DonorAlert();
            alert.setRequestId(requestId);
            alert.setDonorId(donorId);
            alert.setWave(wave);
            alerts.save(alert);
            sent.add(alert);

            // Privacy by design: area-level location only, never patient details (US-3.6).
            String area = request.getRequesterCity() != null ? request.getRequesterCity() : "your area";
            notifications.notifyUser(donor.getUserId(), Notification.Type.EMERGENCY_ALERT,
                    "Urgent: " + request.getBloodGroup().code() + " blood needed",
                    "A patient near " + area + " urgently needs "
                            + request.getBloodGroup().code()
                            + ". Can you donate? Open the app to respond.",
                    "/donor/alerts", "DonorAlert", alert.getId(),
                    NotificationOutbox.Channel.SMS, NotificationOutbox.Channel.PUSH);
        }

        if (sent.isEmpty()) {
            throw ApiException.businessRule("No new donors to alert (all already alerted for this request)");
        }
        audit.record("ALERT_WAVE_SENT", "BloodRequest", requestId.toString(),
                null, Map.of("wave", wave, "donors", sent.size()));
        ws.emergencyBoard(Map.of("event", "WAVE_SENT", "requestId", requestId.toString(),
                "wave", wave, "donors", sent.size()));
        return sent;
    }

    @Transactional
    public DonorAlert respond(UUID alertId, UUID donorUserId, boolean accept, String declineReason) {
        Donor donor = donors.findByUserId(donorUserId)
                .orElseThrow(() -> ApiException.notFound("Donor profile"));
        DonorAlert alert = alerts.findByIdAndDonorId(alertId, donor.getId())
                .orElseThrow(() -> ApiException.notFound("Alert"));
        if (alert.getResponse() != AlertResponse.PENDING) {
            throw ApiException.illegalTransition("Alert already answered (" + alert.getResponse() + ")");
        }
        alert.setResponse(accept ? AlertResponse.ACCEPTED : AlertResponse.DECLINED);
        alert.setRespondedAt(Instant.now());
        alert.setDeclineReason(accept ? null : declineReason);

        audit.record(accept ? "ALERT_ACCEPTED" : "ALERT_DECLINED",
                "DonorAlert", alertId.toString(), null,
                Map.of("requestId", alert.getRequestId().toString()));
        ws.emergencyBoard(Map.of("event", accept ? "DONOR_ACCEPTED" : "DONOR_DECLINED",
                "requestId", alert.getRequestId().toString(),
                "accepted", alerts.countByRequestIdAndResponse(alert.getRequestId(), AlertResponse.ACCEPTED)));
        return alert;
    }

    @Transactional(readOnly = true)
    public List<DonorAlert> alertsForRequest(UUID requestId) {
        return alerts.findByRequestIdOrderByWaveAscSentAtAsc(requestId);
    }
}
