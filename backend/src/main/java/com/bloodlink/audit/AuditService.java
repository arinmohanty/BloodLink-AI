package com.bloodlink.audit;

import com.bloodlink.auth.security.AuthPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Domain modules call {@code audit.record(...)} inside their business transaction,
 * so the audit row commits atomically with the change it describes. (Deliberately
 * NOT async/REQUIRES_NEW like security events: an audited action without its audit
 * row would violate FR-10.)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    @Repository
    public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {}

    private final AuditLogRepository repository;

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void record(String action, String entityType, String entityId,
                       Map<String, Object> before, Map<String, Object> after) {
        AuditLog entry = new AuditLog();
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setBeforeState(before);
        entry.setAfterState(after);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal principal) {
            entry.setActorUserId(principal.userId());
            entry.setActorRole(principal.role().name());
        }
        repository.save(entry);
    }
}
