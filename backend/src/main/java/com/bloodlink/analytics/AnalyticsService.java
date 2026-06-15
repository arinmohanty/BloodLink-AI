package com.bloodlink.analytics;

import com.bloodlink.analytics.dto.AnalyticsDtos.*;
import com.bloodlink.auth.AuthRepositories.UserRepository;
import com.bloodlink.bloodbank.BankRepositories.BloodUnitRepository;
import com.bloodlink.bloodbank.BankRepositories.HospitalRepository;
import com.bloodlink.common.Enums.Priority;
import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.common.Enums.UnitStatus;
import com.bloodlink.donor.DonorRepositories.DonorRepository;
import com.bloodlink.request.RequestRepositories.BloodRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int LOW_STOCK_THRESHOLD = 5;

    private final AnalyticsRepository analytics;
    private final DonorRepository donors;
    private final UserRepository users;
    private final HospitalRepository hospitals;
    private final BloodUnitRepository units;
    private final BloodRequestRepository requests;

    public ExecutiveAnalytics executive() {
        long totalDonors = donors.count();
        long activeDonors = donors.countByAlertConsentTrueAndPermanentDeferralFalse();
        long unitsAvailable = units.countByStatus(UnitStatus.AVAILABLE);
        long hospitalsConnected = hospitals.count();
        long emergency7d = requests.countByPriorityAndStatus(Priority.CRITICAL, RequestStatus.PENDING)
                + requests.countByPriorityAndStatus(Priority.CRITICAL, RequestStatus.APPROVED);

        // groups below the low-stock threshold are "critical"
        List<String> critical = analytics.groupStock().stream()
                .filter(g -> g.getAvailable() <= LOW_STOCK_THRESHOLD)
                .map(AnalyticsRepository.GroupStockRow::getGrp)
                .toList();

        List<DemandSupplyPoint> ds = analytics.demandSupplyWeekly().stream()
                .map(r -> new DemandSupplyPoint(r.getPeriod(), r.getDemand(), r.getSupply()))
                .toList();

        List<Recommendation> recs = new ArrayList<>();
        for (String g : critical) {
            recs.add(new Recommendation("low-" + g, "CRITICAL",
                    g + " stock is at or below the low-stock threshold — consider a targeted campaign.",
                    "/bank/campaigns"));
        }
        if (recs.isEmpty()) {
            recs.add(new Recommendation("ok", "INFO", "All blood groups are above the low-stock threshold.", null));
        }

        return new ExecutiveAnalytics(totalDonors, activeDonors, unitsAvailable, hospitalsConnected,
                emergency7d, critical, ds, recs);
    }

    public InventoryAnalytics inventory() {
        List<GroupStock> byGroup = analytics.groupStock().stream()
                .map(r -> new GroupStock(r.getGrp(), r.getAvailable(), r.getReserved(), r.getExpiringSoon()))
                .toList();
        List<StatusCount> status = analytics.statusBreakdown().stream()
                .map(r -> new StatusCount(r.getStatus(), r.getCnt()))
                .toList();
        List<WeeklyFlow> flow = analytics.weeklyFlow().stream()
                .map(r -> new WeeklyFlow(r.getWeek(), r.getCollected(), r.getDistributed(), r.getExpired()))
                .toList();
        return new InventoryAnalytics(byGroup, status, flow);
    }

    public DemandSupplyAnalytics demandSupply(String granularity) {
        // weekly aggregation backs all granularities in v1; finer/coarser buckets
        // are a query swap (documented as the scale path).
        List<DemandSupplyPoint> series = analytics.demandSupplyWeekly().stream()
                .map(r -> new DemandSupplyPoint(r.getPeriod(), r.getDemand(), r.getSupply()))
                .toList();
        long totalDemand = series.stream().mapToLong(DemandSupplyPoint::demand).sum();
        long totalSupply = series.stream().mapToLong(DemandSupplyPoint::supply).sum();
        String insight = totalDemand > totalSupply
                ? "Demand has outpaced supply over the period by " + (totalDemand - totalSupply)
                  + " units — increase collections or run campaigns."
                : "Supply is keeping pace with demand over the period.";
        return new DemandSupplyAnalytics(granularity, series, insight);
    }

    public EmergencyAnalytics emergency() {
        var f = analytics.emergencyFunnel();
        long created = f == null ? 0 : f.getCreated();
        long matched = f == null ? 0 : f.getMatched();
        long responded = f == null ? 0 : f.getResponded();
        long fulfilled = f == null ? 0 : f.getFulfilled();

        double matchRate = created == 0 ? 0 : round(matched * 100.0 / created);
        double successRate = created == 0 ? 0 : round(fulfilled * 100.0 / created);
        double avgHours = round(analytics.avgFulfillmentHours() == null ? 0 : analytics.avgFulfillmentHours());

        List<FunnelStage> funnel = List.of(
                new FunnelStage("Created", created),
                new FunnelStage("Matched", matched),
                new FunnelStage("Donor accepted", responded),
                new FunnelStage("Fulfilled", fulfilled));
        List<EmergencyTrendPoint> trend = analytics.emergencyTrend().stream()
                .map(r -> new EmergencyTrendPoint(r.getDay(), r.getCreated(), r.getFulfilled()))
                .toList();
        return new EmergencyAnalytics(matchRate, successRate, avgHours, funnel, trend);
    }

    public DonorBehaviorAnalytics donorBehavior() {
        long active = donors.countByAlertConsentTrueAndPermanentDeferralFalse();
        long total = donors.count();
        long inactive = Math.max(0, total - active);

        List<FrequencyBucket> buckets = analytics.frequencyBuckets().stream()
                .map(r -> new FrequencyBucket(r.getBucket(), r.getCnt()))
                .toList();
        // retention proxy: share of donors with >1 donation (i.e. not in the 0/1-2 first bucket only)
        long repeat = buckets.stream().filter(b -> b.bucket().equals("3-5") || b.bucket().equals("6+"))
                .mapToLong(FrequencyBucket::count).sum();
        double retention = total == 0 ? 0 : round(repeat * 100.0 / total);

        List<LapsingDonor> lapsing = analytics.lapsingDonors().stream()
                .map(r -> new LapsingDonor(r.getDonorId(), r.getName(), r.getLastDonation()))
                .toList();
        return new DonorBehaviorAnalytics(active, inactive, retention, buckets, lapsing);
    }

    private double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
