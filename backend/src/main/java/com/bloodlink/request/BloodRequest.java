package com.bloodlink.request;

import com.bloodlink.common.BloodGroup;
import com.bloodlink.common.Enums.BloodComponent;
import com.bloodlink.common.Enums.Priority;
import com.bloodlink.common.Enums.RequestOrigin;
import com.bloodlink.common.Enums.RequestStatus;
import com.bloodlink.common.error.ApiException;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A blood request and its state machine (architecture.md §3.2). */
@Entity
@Table(name = "blood_requests", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class BloodRequest {

    private static final Map<RequestStatus, Set<RequestStatus>> ALLOWED = Map.of(
            RequestStatus.PENDING, Set.of(RequestStatus.APPROVED, RequestStatus.REJECTED, RequestStatus.CANCELLED),
            RequestStatus.APPROVED, Set.of(RequestStatus.PARTIALLY_FULFILLED, RequestStatus.FULFILLED, RequestStatus.CANCELLED),
            RequestStatus.PARTIALLY_FULFILLED, Set.of(RequestStatus.FULFILLED, RequestStatus.CANCELLED),
            RequestStatus.FULFILLED, Set.of(),
            RequestStatus.REJECTED, Set.of(),
            RequestStatus.CANCELLED, Set.of());

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "tracking_code", nullable = false, unique = true)
    private String trackingCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestOrigin origin;

    @Column(name = "hospital_id")
    private UUID hospitalId;

    @Column(name = "assigned_blood_bank_id")
    private UUID assignedBloodBankId;

    @Column(name = "requester_name")
    private String requesterName;

    @Column(name = "requester_phone")
    private String requesterPhone;

    @Column(name = "requester_city")
    private String requesterCity;

    @Column(name = "requester_hospital_name")
    private String requesterHospitalName;

    @Column(name = "blood_group", nullable = false)
    private BloodGroup bloodGroup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BloodComponent component = BloodComponent.WHOLE_BLOOD;

    @Column(name = "units_requested", nullable = false)
    private int unitsRequested;

    @Column(name = "units_fulfilled", nullable = false)
    private int unitsFulfilled;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority = Priority.ROUTINE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "needed_by")
    private Instant neededBy;

    private String notes;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    /** The only way status changes. Returns the old status for the history row. */
    public RequestStatus transitionTo(RequestStatus target) {
        if (!ALLOWED.get(status).contains(target)) {
            throw ApiException.illegalTransition(
                    "Request " + trackingCode + " cannot move " + status + " -> " + target);
        }
        RequestStatus from = status;
        status = target;
        return from;
    }
}
