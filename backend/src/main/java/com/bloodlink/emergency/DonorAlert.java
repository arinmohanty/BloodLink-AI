package com.bloodlink.emergency;

import com.bloodlink.common.Enums.AlertResponse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * One emergency alert sent to one donor for one request. Response timestamps are
 * the training labels for AI-4 (donor response prediction).
 */
@Entity
@Table(name = "donor_alerts", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class DonorAlert {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "donor_id", nullable = false)
    private UUID donorId;

    @Column(nullable = false)
    private int wave = 1;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertResponse response = AlertResponse.PENDING;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "decline_reason")
    private String declineReason;

    /** AI-4 probability snapshot at send time (null until Phase 6 wires the model). */
    @Column(name = "predicted_response_prob")
    private Double predictedResponseProb;
}
