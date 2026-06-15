package com.bloodlink.emergency;

import com.bloodlink.common.Enums.AlertResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DonorAlertRepository extends JpaRepository<DonorAlert, UUID> {

    List<DonorAlert> findByRequestIdOrderByWaveAscSentAtAsc(UUID requestId);

    Page<DonorAlert> findByDonorIdOrderBySentAtDesc(UUID donorId, Pageable pageable);

    Optional<DonorAlert> findByIdAndDonorId(UUID id, UUID donorId);

    boolean existsByRequestIdAndDonorId(UUID requestId, UUID donorId);

    @Query("select coalesce(max(a.wave), 0) from DonorAlert a where a.requestId = :requestId")
    int maxWave(@Param("requestId") UUID requestId);

    long countByRequestIdAndResponse(UUID requestId, AlertResponse response);

    /** Historical response rates for a candidate set — one grouped query, not N+1. */
    @Query("""
            select a.donorId as donorId,
                   sum(case when a.response = com.bloodlink.common.Enums.AlertResponse.ACCEPTED then 1 else 0 end) as accepted,
                   count(a) as total
            from DonorAlert a
            where a.donorId in :donorIds
            group by a.donorId
            """)
    List<ResponseStats> responseStats(@Param("donorIds") Collection<UUID> donorIds);

    interface ResponseStats {
        UUID getDonorId();
        long getAccepted();
        long getTotal();
    }
}
