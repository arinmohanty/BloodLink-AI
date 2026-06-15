package com.bloodlink.notification;

import com.bloodlink.notification.NotificationRepositories.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Polls PENDING outbox rows every 5 s and pushes them through channel adapters.
 * Failures retry with exponential backoff (30s · 2^attempt, max 5 attempts → FAILED).
 * Single-instance scheduling in v1; guard with ShedLock when running replicas
 * (architecture §8).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxDispatcher {

    private static final int MAX_ATTEMPTS = 5;

    private final OutboxRepository outbox;
    private final JavaMailSender mailSender;
    private final SimpMessagingTemplate websocket;

    @Value("${bloodlink.mail.from}")
    private String mailFrom;

    @Scheduled(fixedDelayString = "PT5S")
    @Transactional
    public void dispatchPending() {
        List<NotificationOutbox> batch = outbox
                .findTop50ByStatusAndNextAttemptAtBeforeOrderByNextAttemptAtAsc(
                        NotificationOutbox.Status.PENDING, Instant.now());
        for (NotificationOutbox row : batch) {
            try {
                send(row);
                row.setStatus(NotificationOutbox.Status.SENT);
            } catch (Exception e) {
                int attempts = row.getAttempts() + 1;
                row.setAttempts(attempts);
                row.setLastError(truncate(e.getMessage(), 500));
                if (attempts >= MAX_ATTEMPTS) {
                    row.setStatus(NotificationOutbox.Status.FAILED);
                    log.error("Outbox row {} permanently failed ({})", row.getId(), row.getChannel(), e);
                } else {
                    row.setNextAttemptAt(Instant.now().plus(
                            Duration.ofSeconds(30L * (1L << attempts))));
                }
            }
        }
    }

    private void send(NotificationOutbox row) {
        Map<String, Object> p = row.getPayload();
        switch (row.getChannel()) {
            case IN_APP -> {
                // Realtime push to the user's personal queue; the Notification row
                // itself was already committed with the business transaction.
                if (row.getRecipientUserId() != null) {
                    websocket.convertAndSendToUser(
                            row.getRecipientUserId().toString(), "/queue/notifications", p);
                }
            }
            case EMAIL -> {
                String to = row.getRecipientAddress();
                if (to == null) {
                    throw new IllegalStateException("EMAIL outbox row without address; "
                            + "resolve user email at enqueue time");
                }
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(mailFrom);
                message.setTo(to);
                message.setSubject(String.valueOf(p.get("title")));
                message.setText(String.valueOf(p.get("body")));
                mailSender.send(message);
            }
            // Gateway abstraction (PRD §6.1-11): real providers are drop-in adapters;
            // dev/demo logs the message — visible, free, and offline-friendly.
            case SMS -> log.info("[SMS-SIM] to={} body={}",
                    row.getRecipientUserId() != null ? row.getRecipientUserId() : row.getRecipientAddress(),
                    p.get("body"));
            case PUSH -> log.info("[PUSH-SIM] to={} title={}", row.getRecipientUserId(), p.get("title"));
        }
    }

    private String truncate(String s, int max) {
        return s == null ? "unknown error" : s.length() <= max ? s : s.substring(0, max);
    }
}
