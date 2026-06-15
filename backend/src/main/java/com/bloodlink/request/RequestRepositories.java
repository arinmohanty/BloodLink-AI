package com.bloodlink.request;

import com.bloodlink.common.Enums.Priority;
import com.bloodlink.common.Enums.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RequestRepositories {

    private RequestRepositories() {}

    @Repository
    public interface BloodRequestRepository extends JpaRepository<BloodRequest, UUID> {

        Optional<BloodRequest> findByTrackingCode(String trackingCode);

        Page<BloodRequest> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId, Pageable pageable);

        /** Bank inbox: requests assigned to this bank, or unassigned pending ones. */
        @Query("""
                select r from BloodRequest r
                where (r.assignedBloodBankId = :bankId
                       or (r.assignedBloodBankId is null and r.status = com.bloodlink.common.Enums.RequestStatus.PENDING))
                  and (:status is null or r.status = :status)
                order by case r.priority when com.bloodlink.common.Enums.Priority.CRITICAL then 0
                                         when com.bloodlink.common.Enums.Priority.URGENT then 1
                                         else 2 end,
                         r.neededBy asc nulls last, r.createdAt asc
                """)
        Page<BloodRequest> bankInbox(@Param("bankId") UUID bankId,
                                     @Param("status") RequestStatus status,
                                     Pageable pageable);

        List<BloodRequest> findByStatusInOrderByCreatedAtDesc(List<RequestStatus> statuses);

        long countByPriorityAndStatus(Priority priority, RequestStatus status);
    }

    @Repository
    public interface RequestStatusHistoryRepository extends JpaRepository<RequestStatusHistory, UUID> {
        List<RequestStatusHistory> findByRequestIdOrderByCreatedAtAsc(UUID requestId);
    }

    @Repository
    public interface UnitReservationRepository extends JpaRepository<UnitReservation, UUID> {
        List<UnitReservation> findByRequestIdAndStatus(UUID requestId, UnitReservation.Status status);
    }
}
