package com.bloodlink.request;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** Append-only transition log; the backbone of SLA analytics and the tracking timeline. */
@Entity
@Table(name = "request_status_history", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class RequestStatusHistory {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "from_status")
    private String fromStatus;

    @Column(name = "to_status", nullable = false)
    private String toStatus;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
