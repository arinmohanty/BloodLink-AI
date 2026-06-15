package com.bloodlink.notification;

import com.bloodlink.notification.NotificationRepositories.NotificationRepository;
import com.bloodlink.notification.NotificationRepositories.OutboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * The single entry point other modules use to notify users. The in-app row and the
 * outbox rows join the caller's transaction (MANDATORY): a committed business change
 * and its notifications are atomic; an aborted one leaves no ghost notifications.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final OutboxRepository outbox;

    @Transactional(propagation = Propagation.MANDATORY)
    public Notification notifyUser(UUID userId, Notification.Type type,
                                   String title, String body, String linkPath,
                                   String aggregateType, UUID aggregateId,
                                   NotificationOutbox.Channel... extraChannels) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setLinkPath(linkPath);
        notifications.save(notification);

        // IN_APP outbox row drives the realtime WebSocket push for the bell/toast.
        enqueue(aggregateType, aggregateId, NotificationOutbox.Channel.IN_APP, userId, null,
                Map.of("notificationId", notification.getId().toString(),
                        "title", title, "body", body, "type", type.name()));

        for (NotificationOutbox.Channel channel : extraChannels) {
            enqueue(aggregateType, aggregateId, channel, userId, null,
                    Map.of("title", title, "body", body));
        }
        return notification;
    }

    /** For recipients without an account (e.g., public emergency requesters). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void notifyAddress(String address, NotificationOutbox.Channel channel,
                              String title, String body, String aggregateType, UUID aggregateId) {
        enqueue(aggregateType, aggregateId, channel, null, address,
                Map.of("title", title, "body", body));
    }

    private void enqueue(String aggregateType, UUID aggregateId, NotificationOutbox.Channel channel,
                         UUID userId, String address, Map<String, Object> payload) {
        NotificationOutbox row = new NotificationOutbox();
        row.setAggregateType(aggregateType);
        row.setAggregateId(aggregateId);
        row.setChannel(channel);
        row.setRecipientUserId(userId);
        row.setRecipientAddress(address);
        row.setPayload(payload);
        outbox.save(row);
    }
}
