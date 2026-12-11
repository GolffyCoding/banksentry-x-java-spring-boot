package com.banksentryx.engine;

import com.banksentryx.domain.AuditEvent;
import com.banksentryx.repository.AuditEventRepository;
import com.banksentryx.security.AuthUser;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * Tamper-evident audit logger. Each event gets a SHA-256 hash over
 * (actor|action|resource|timestamp|details|prevHash) and records the hash of the
 * immediately preceding event — forming a chain so single-event tampering is detectable
 * (event N+1 still references the old hash of N).
 */
@Component
public class AuditLogger {

    private final AuditEventRepository repo;

    public AuditLogger(AuditEventRepository repo) {
        this.repo = repo;
    }

    public AuditEvent log(String actor, String action, String resourceType, String resourceId, Map<String, Object> details) {
        AuthUser u = TenantContext.current();
        Long tenantId = u != null ? u.tenantId() : null;
        if (actor == null) {
            actor = u != null ? u.username() : "system";
        }
        return log(tenantId, actor, action, resourceType, resourceId, details);
    }

    /**
     * Explicit-tenant overload for background jobs (Rule Engine, Response Engine, Event Simulator)
     * that run without a SecurityContext / TenantContext. Without this, audit events from
     * background processing had tenantId=null and were invisible in the tenant-scoped audit view.
     */
    public AuditEvent log(Long tenantId, String actor, String action, String resourceType, String resourceId, Map<String, Object> details) {
        if (actor == null) actor = "system";
        String detailsJson = details == null ? "{}" : JsonUtil.toJson(details);
        // Hash chain: anchor to the most recently inserted event's hash.
        AuditEvent prev = repo.findFirstByOrderByIdDesc();
        String prevHash = (prev != null && prev.getHash() != null) ? prev.getHash() : "genesis";
        AuditEvent ev = AuditEvent.builder()
                .tenantId(tenantId)
                .actor(actor)
                .action(action)
                .resourceType(resourceType)
                .resourceId(resourceId)
                .detailsJson(detailsJson)
                .prevHash(prevHash)
                .build();
        ev.setTimestamp(java.time.Instant.now());
        String base = actor + "|" + action + "|" + resourceType + "|" + resourceId + "|"
                + ev.getTimestamp() + "|" + detailsJson + "|" + prevHash;
        ev.setHash(sha256(base));
        return repo.save(ev);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return "sha256:" + sb;
        } catch (Exception e) {
            return "err:" + e.getMessage();
        }
    }
}
