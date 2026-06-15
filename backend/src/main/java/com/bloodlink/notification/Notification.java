package com.bloodlink.notification;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** In-app inbox entry. */
@Entity
@Table(name = "notifications", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    public enum Type { EMERGENCY_ALERT, REQUEST_UPDATE, REMINDER, CAMP, CAMPAIGN, SYSTEM }

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String body;

    @Column(name = "link_path")
    private String linkPath;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
