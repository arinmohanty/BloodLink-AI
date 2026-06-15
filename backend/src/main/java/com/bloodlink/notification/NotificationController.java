package com.bloodlink.notification;

import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.web.PageResponse;
import com.bloodlink.notification.NotificationRepositories.NotificationRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "notifications", description = "In-app notification inbox")
public class NotificationController {

    private final NotificationRepository notifications;

    public record NotificationResponse(UUID id, String type, String title, String body,
                                       String linkPath, boolean read, Instant createdAt) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getType().name(), n.getTitle(),
                    n.getBody(), n.getLinkPath(), n.getReadAt() != null, n.getCreatedAt());
        }
    }

    @GetMapping
    public PageResponse<NotificationResponse> list(@AuthenticationPrincipal AuthPrincipal principal,
                                                   @RequestParam(defaultValue = "false") boolean unreadOnly,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100));
        var result = unreadOnly
                ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(principal.userId(), pageable)
                : notifications.findByUserIdOrderByCreatedAtDesc(principal.userId(), pageable);
        return PageResponse.from(result, NotificationResponse::from);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal AuthPrincipal principal) {
        return Map.of("unread", notifications.countByUserIdAndReadAtIsNull(principal.userId()));
    }

    @PostMapping("/{id}/read")
    @Transactional
    public NotificationResponse markRead(@AuthenticationPrincipal AuthPrincipal principal,
                                         @PathVariable UUID id) {
        Notification n = notifications.findById(id)
                .filter(x -> x.getUserId().equals(principal.userId()))
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
        return NotificationResponse.from(n);
    }

    @PostMapping("/read-all")
    @Transactional
    public Map<String, Integer> readAll(@AuthenticationPrincipal AuthPrincipal principal) {
        return Map.of("marked", notifications.markAllRead(principal.userId(), Instant.now()));
    }
}
