package com.bloodlink.analytics.dto;

import java.util.List;

/** Response DTOs for the analytics dashboards (api-design §3.9). Mirrors the
 *  frontend types in features/analytics/types.ts. */
public final class AnalyticsDtos {

    private AnalyticsDtos() {}

    public record Recommendation(String id, String severity, String text, String actionPath) {}

    public record DemandSupplyPoint(String period, long demand, long supply) {}

    public record ExecutiveAnalytics(
            long totalDonors,
            long activeDonors,
            long unitsAvailable,
            long hospitalsConnected,
            long emergencyRequests7d,
            List<String> criticalGroups,
            List<DemandSupplyPoint> demandSupply,
            List<Recommendation> recommendations) {}

    public record GroupStock(String group, long available, long reserved, long expiringSoon) {}

    public record StatusCount(String status, long count) {}

    public record WeeklyFlow(String week, long collected, long distributed, long expired) {}

    public record InventoryAnalytics(
            List<GroupStock> byGroup,
            List<StatusCount> statusBreakdown,
            List<WeeklyFlow> weeklyFlow) {}

    public record DemandSupplyAnalytics(String granularity, List<DemandSupplyPoint> series, String insight) {}

    public record FunnelStage(String stage, long count) {}

    public record EmergencyTrendPoint(String day, long created, long fulfilled) {}

    public record EmergencyAnalytics(
            double matchRatePct,
            double successRatePct,
            double avgFulfillmentHours,
            List<FunnelStage> funnel,
            List<EmergencyTrendPoint> trend) {}

    public record FrequencyBucket(String bucket, long count) {}

    public record LapsingDonor(String donorId, String name, String lastDonation) {}

    public record DonorBehaviorAnalytics(
            long activeDonors,
            long inactiveDonors,
            double retentionRatePct,
            List<FrequencyBucket> frequencyBuckets,
            List<LapsingDonor> lapsing) {}
}
