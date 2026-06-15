package com.bloodlink.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Append-only authn/authz signal log (DB role has no UPDATE/DELETE on this table). */
@Entity
@Table(name = "security_events", schema = "core")
@Getter
@Setter
@NoArgsConstructor
public class SecurityEvent {

    public enum Type {
        LOGIN_SUCCESS, LOGIN_FAILURE, LOCKOUT, TOKEN_REUSE,
        ACCESS_DENIED, PASSWORD_RESET, LOGOUT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "email_attempted")
    private String emailAttempted;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private Type eventType;

    @Column(name = "ip_address", columnDefinition = "inet")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
