package com.bloodlink.request;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Reservation event linking a unit to a request. The DB's partial unique index
 * (one ACTIVE row per unit) backs up the application-level optimistic lock.
 */
@Entity
@Table(name = "unit_reservations", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class UnitReservation {

    public enum Status { ACTIVE, RELEASED, FULFILLED }

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "unit_id", nullable = false)
    private UUID unitId;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.ACTIVE;

    @Column(name = "reserved_by", nullable = false)
    private UUID reservedBy;

    @Column(name = "reserved_at", nullable = false)
    private Instant reservedAt = Instant.now();

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;
}
