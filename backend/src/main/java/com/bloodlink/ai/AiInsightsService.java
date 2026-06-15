package com.bloodlink.ai;

import com.bloodlink.ai.dto.AiDtos.*;
import com.bloodlink.analytics.AnalyticsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the AI insights feed (US-9.1, US-8.3): takes current per-group stock,
 * asks AI-3 to evaluate shortage, and renders natural-language insights from the
 * HIGH/CRITICAL assessments. If the AI service is down (circuit open), the feed is
 * simply empty — the dashboards still render (advisory-only, AD-3).
 */
@Service
@RequiredArgsConstructor
public class AiInsightsService {

    public record Insight(String id, String severity, String title, String detail) {}

    public record InsightsResponse(List<Insight> insights, List<ShortageItemOut> shortages) {}

    private final AnalyticsRepository analytics;
    private final AiClient aiClient;

    @Transactional(readOnly = true)
    public InsightsResponse insights() {
        List<ShortageItemIn> items = analytics.groupStock().stream()
                .map(g -> new ShortageItemIn(g.getGrp(), "WHOLE_BLOOD", (int) g.getAvailable()))
                .toList();

        var evaluated = aiClient.evaluateShortage(new ShortageRequest(items, true));
        if (evaluated.isEmpty()) {
            return new InsightsResponse(List.of(), List.of());
        }

        List<ShortageItemOut> shortages = evaluated.get().assessments();
        List<Insight> insights = new ArrayList<>();
        for (ShortageItemOut s : shortages) {
            if (s.riskLevel().equals("CRITICAL") || s.riskLevel().equals("HIGH")) {
                String when = s.daysUntilShortage() == null ? "soon" : "within " + s.daysUntilShortage() + " days";
                insights.add(new Insight(
                        "shortage-" + s.bloodGroup(),
                        s.riskLevel(),
                        s.bloodGroup() + " inventory is projected to become critical " + when,
                        s.recommendation()));
            }
        }
        // Sort CRITICAL ahead of HIGH for the feed.
        insights.sort((a, b) -> Boolean.compare(b.severity().equals("CRITICAL"), a.severity().equals("CRITICAL")));
        return new InsightsResponse(insights, shortages);
    }

    @Transactional(readOnly = true)
    public ForecastResponse forecast(String bloodGroup, String horizon) {
        return aiClient.getForecast(bloodGroup, horizon)
                .orElse(new ForecastResponse(bloodGroup, "DEMAND_XGB", List.of()));
    }
}
