package com.bloodlink.audit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SecurityEventService {

    @Repository
    public interface SecurityEventRepository extends JpaRepository<SecurityEvent, Long> {}

    private final SecurityEventRepository repository;

    /**
     * REQUIRES_NEW + best-effort: a security log failure must never roll back or
     * block the business transaction (e.g., a successful login).
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(SecurityEvent.Type type, UUID userId, String emailAttempted, HttpServletRequest request) {
        try {
            SecurityEvent event = new SecurityEvent();
            event.setEventType(type);
            event.setUserId(userId);
            event.setEmailAttempted(emailAttempted);
            if (request != null) {
                event.setIpAddress(clientIp(request));
                event.setUserAgent(truncate(request.getHeader("User-Agent"), 400));
            }
            repository.save(event);
        } catch (Exception e) {
            log.error("Failed to record security event {} for {}", type, emailAttempted, e);
        }
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }

    private String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
