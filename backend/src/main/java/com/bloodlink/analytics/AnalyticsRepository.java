package com.bloodlink.analytics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

import com.bloodlink.bloodbank.BloodUnit;

/**
 * Read-only aggregate queries for the analytics dashboards. Native SQL where the
 * aggregation needs PostgreSQL date functions; these would move to materialized
 * views if dashboard load demanded it (architecture §9, roadmap P7 risk).
 * Anchored to BloodUnit so Spring Data has a managed entity to attach to.
 */
@Repository
public interface AnalyticsRepository extends JpaRepository<BloodUnit, java.util.UUID> {

    // --- inventory: global stock per group split by status of interest ---
    @Query(value = """
            select u.blood_group as grp,
                   count(*) filter (where u.status = 'AVAILABLE')                              as available,
                   count(*) filter (where u.status = 'RESERVED')                               as reserved,
                   count(*) filter (where u.status = 'AVAILABLE'
                                    and u.expiry_date <= current_date + 7)                     as expiring_soon
            from core.blood_units u
            group by u.blood_group
            order by u.blood_group
            """, nativeQuery = true)
    List<GroupStockRow> groupStock();

    interface GroupStockRow { String getGrp(); long getAvailable(); long getReserved(); long getExpiringSoon(); }

    @Query(value = "select status as status, count(*) as cnt from core.blood_units group by status", nativeQuery = true)
    List<StatusCountRow> statusBreakdown();

    interface StatusCountRow { String getStatus(); long getCnt(); }

    // --- inventory weekly flow over the last 8 weeks ---
    @Query(value = """
            with weeks as (
              select generate_series(date_trunc('week', current_date) - interval '7 week',
                                     date_trunc('week', current_date), interval '1 week') as wk
            )
            select to_char(w.wk, 'YYYY-MM-DD') as week,
                   (select count(*) from core.blood_units u
                      where date_trunc('week', u.collected_on) = w.wk)                          as collected,
                   (select count(*) from core.blood_units u
                      where u.status = 'DISTRIBUTED'
                        and date_trunc('week', u.updated_at) = w.wk)                            as distributed,
                   (select count(*) from core.blood_units u
                      where u.status = 'EXPIRED'
                        and date_trunc('week', u.updated_at) = w.wk)                            as expired
            from weeks w order by w.wk
            """, nativeQuery = true)
    List<WeeklyFlowRow> weeklyFlow();

    interface WeeklyFlowRow { String getWeek(); long getCollected(); long getDistributed(); long getExpired(); }

    // --- emergency funnel (critical requests) ---
    @Query(value = """
            select count(*) filter (where true)                                                 as created,
                   count(*) filter (where exists (select 1 from core.donor_alerts a where a.request_id = r.id)) as matched,
                   count(*) filter (where exists (select 1 from core.donor_alerts a
                                                  where a.request_id = r.id and a.response = 'ACCEPTED')) as responded,
                   count(*) filter (where r.status in ('FULFILLED','PARTIALLY_FULFILLED'))       as fulfilled
            from core.blood_requests r
            where r.priority = 'CRITICAL'
            """, nativeQuery = true)
    FunnelRow emergencyFunnel();

    interface FunnelRow { long getCreated(); long getMatched(); long getResponded(); long getFulfilled(); }

    // --- emergency daily trend (last 14 days) ---
    @Query(value = """
            with days as (
              select generate_series(current_date - 13, current_date, interval '1 day')::date as d
            )
            select to_char(d.d, 'MM-DD') as day,
                   (select count(*) from core.blood_requests r
                      where r.priority = 'CRITICAL' and r.created_at::date = d.d)                as created,
                   (select count(*) from core.blood_requests r
                      where r.priority = 'CRITICAL' and r.status = 'FULFILLED'
                        and r.updated_at::date = d.d)                                            as fulfilled
            from days d order by d.d
            """, nativeQuery = true)
    List<EmergencyTrendRow> emergencyTrend();

    interface EmergencyTrendRow { String getDay(); long getCreated(); long getFulfilled(); }

    // --- average fulfillment time (hours) for critical requests ---
    @Query(value = """
            select coalesce(avg(extract(epoch from (h.fulfilled_at - r.created_at)) / 3600.0), 0)
            from core.blood_requests r
            join (select request_id, min(created_at) as fulfilled_at
                  from core.request_status_history where to_status = 'FULFILLED'
                  group by request_id) h on h.request_id = r.id
            where r.priority = 'CRITICAL'
            """, nativeQuery = true)
    Double avgFulfillmentHours();

    // --- demand vs supply: requested units vs distributed units, weekly (last 12 weeks) ---
    @Query(value = """
            with weeks as (
              select generate_series(date_trunc('week', current_date) - interval '11 week',
                                     date_trunc('week', current_date), interval '1 week') as wk
            )
            select to_char(w.wk, 'YYYY-MM-DD') as period,
                   (select coalesce(sum(r.units_requested),0) from core.blood_requests r
                      where date_trunc('week', r.created_at) = w.wk)                             as demand,
                   (select count(*) from core.blood_units u
                      where u.status = 'DISTRIBUTED' and date_trunc('week', u.updated_at) = w.wk) as supply
            from weeks w order by w.wk
            """, nativeQuery = true)
    List<DemandSupplyRow> demandSupplyWeekly();

    interface DemandSupplyRow { String getPeriod(); long getDemand(); long getSupply(); }

    // --- donor frequency buckets ---
    @Query(value = """
            select bucket, count(*) as cnt from (
              select case when c = 0 then '0'
                          when c between 1 and 2 then '1-2'
                          when c between 3 and 5 then '3-5'
                          else '6+' end as bucket
              from (select d.id, count(dn.id) as c
                    from core.donors d left join core.donations dn on dn.donor_id = d.id
                    group by d.id) t
            ) b group by bucket order by bucket
            """, nativeQuery = true)
    List<FrequencyRow> frequencyBuckets();

    interface FrequencyRow { String getBucket(); long getCnt(); }

    // --- lapsing donors: last donation > 180 days ago (or never), top 10 ---
    @Query(value = """
            select d.id::text as donor_id, u.full_name as name,
                   to_char(d.last_donation_date, 'YYYY-MM-DD') as last_donation
            from core.donors d join core.users u on u.id = d.user_id
            where d.permanent_deferral = false
              and (d.last_donation_date is null or d.last_donation_date < current_date - 180)
            order by d.last_donation_date asc nulls last
            limit 10
            """, nativeQuery = true)
    List<LapsingRow> lapsingDonors();

    interface LapsingRow { String getDonorId(); String getName(); String getLastDonation(); }
}
