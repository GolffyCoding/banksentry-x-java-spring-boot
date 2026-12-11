package com.banksentryx.service;

import com.banksentryx.domain.Incident;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.IncidentRepository;
import com.banksentryx.repository.IncidentEventRepository;
import com.banksentryx.repository.SecurityEventRepository;
import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class IncidentService {

    private final IncidentRepository repo;
    private final AuditLogger audit;
    private final IncidentEventRepository incidentEvents;
    private final SecurityEventRepository securityEvents;

    public IncidentService(IncidentRepository repo, AuditLogger audit,
                           IncidentEventRepository incidentEvents, SecurityEventRepository securityEvents) {
        this.repo = repo;
        this.audit = audit;
        this.incidentEvents = incidentEvents;
        this.securityEvents = securityEvents;
    }

    public Dtos.PageResponse<Dtos.IncidentDto> list(int page, int size, String status) {
        Long tid = TenantContext.requireTenantId();
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Incident> p = repo.findByTenantIdOrderByCreatedAtDesc(tid, pr);
        List<Dtos.IncidentDto> items = p.getContent().stream().map(this::toDto).toList();
        return new Dtos.PageResponse<>(items, new Dtos.PageMeta(p.getTotalElements(), page, size, p.getTotalPages()));
    }

    public Dtos.IncidentDto get(Long id) {
        return toDto(findOwned(id));
    }

    @Transactional
    public Dtos.IncidentDto update(Long id, Dtos.IncidentUpdateRequest req) {
        Incident inc = findOwned(id);
        if (req.status() != null) {
            inc.setStatus(req.status());
            if ("CLOSED".equals(req.status()) || "RESOLVED".equals(req.status())) {
                inc.setClosedAt(Instant.now());
            }
        }
        if (req.severity() != null) inc.setSeverity(req.severity());
        if (req.summary() != null) inc.setSummary(req.summary());
        if (req.verdict() != null) {
            if (!List.of("UNREVIEWED", "CONFIRMED_THREAT", "FALSE_POSITIVE").contains(req.verdict())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ผลตรวจสอบเหตุการณ์ไม่ถูกต้อง");
            }
            inc.setVerdict(req.verdict());
            inc.setVerdictReviewedAt("UNREVIEWED".equals(req.verdict()) ? null : Instant.now());
        }
        inc = repo.save(inc);
        audit.log(TenantContext.actorName(), "INCIDENT_UPDATE", "incident", String.valueOf(inc.getId()),
                Map.of("status", inc.getStatus(), "severity", inc.getSeverity()));
        return toDto(inc);
    }

    @SuppressWarnings("unchecked")
    public List<Dtos.IncidentTimelineEvent> timeline(Long incidentId) {
        findOwned(incidentId);
        return incidentEvents.findByIncidentIdOrderByAddedAtAsc(incidentId).stream()
                .map(link -> securityEvents.findById(link.getEventId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .map(event -> {
                    List<Map<String, Object>> entities = event.getEntitiesJson() == null ? List.of() : JsonUtil.fromJson(event.getEntitiesJson(), List.class);
                    List<String> evidence = event.getRiskEvidenceJson() == null ? List.of() : JsonUtil.fromJson(event.getRiskEvidenceJson(), List.class);
                    return new Dtos.IncidentTimelineEvent(event.getId(), event.getEventId(), event.getEventType(), event.getSourceSystem(),
                            event.getEventTime(), event.getIngestionTime(), event.getProcessedAt(), event.getRiskLevel(), event.getRiskScore(),
                            event.getRiskConfidence(), evidence == null ? List.of() : evidence,
                            entities == null ? List.of() : entities, event.getTraceId());
                }).toList();
    }

    /** Create an incident from the rule engine (internal). Returns the new incident. */
    @Transactional
    public Incident createInternal(Long tenantId, String title, String severity, BigDecimal riskScore,
                                   BigDecimal confidence, List<Map<String, Object>> entities, String summary) {
        Incident inc = Incident.builder()
                .tenantId(tenantId)
                .title(title)
                .severity(severity)
                .status("OPEN")
                .riskScore(riskScore)
                .confidence(confidence)
                .affectedEntitiesJson(JsonUtil.toJson(entities))
                .summary(summary)
                .build();
        inc = repo.save(inc);
        audit.log(tenantId, "rule-engine", "INCIDENT_CREATE", "incident", String.valueOf(inc.getId()),
                Map.of("title", inc.getTitle(), "severity", inc.getSeverity()));
        return inc;
    }

    public long countAll(Long tenantId) { return repo.countByTenantId(tenantId); }
    public long countActive(Long tenantId) { return repo.countByTenantIdAndStatusIn(tenantId, List.of("OPEN", "INVESTIGATING", "CONTAINED")); }
    public long countBySeverityAndOpen(Long tenantId, String severity) {
        return repo.countByTenantIdAndSeverityAndStatusIn(tenantId, severity, List.of("OPEN", "INVESTIGATING"));
    }

    public long countAttackChains(Long tenantId) { return repo.countAttackChains(tenantId); }
    public java.math.BigDecimal averageRiskScore(Long tenantId) { return repo.averageRiskScore(tenantId); }
    public long countReviewedSince(Long tenantId, Instant since) {
        return repo.countByTenantIdAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(tenantId, since, Instant.now());
    }
    public long countFalsePositiveSince(Long tenantId, Instant since) {
        return repo.countByTenantIdAndVerdictAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(tenantId, "FALSE_POSITIVE", since, Instant.now());
    }
    public long countConfirmedThreatSince(Long tenantId, Instant since) {
        return repo.countByTenantIdAndVerdictAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(tenantId, "CONFIRMED_THREAT", since, Instant.now());
    }
    public long countReviewedBetween(Long tenantId, Instant from, Instant to) {
        return repo.countByTenantIdAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(tenantId, from, to);
    }
    public long countFalsePositiveBetween(Long tenantId, Instant from, Instant to) {
        return repo.countByTenantIdAndVerdictAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(tenantId, "FALSE_POSITIVE", from, to);
    }

    public List<Dtos.IncidentDto> recent(Long tenantId, int n) {
        return repo.findByTenantIdOrderByCreatedAtDesc(tenantId, PageRequest.of(0, n, Sort.by(Sort.Direction.DESC, "createdAt")))
                .stream().map(this::toDto).toList();
    }

    private Incident findOwned(Long id) {
        Incident inc = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ incident"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(inc.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return inc;
    }

    @SuppressWarnings("unchecked")
    public Dtos.IncidentDto toDto(Incident inc) {
        List<Map<String, Object>> entities = inc.getAffectedEntitiesJson() == null ? List.of() :
                JsonUtil.fromJson(inc.getAffectedEntitiesJson(), List.class);
        if (entities == null) entities = List.of();
        return new Dtos.IncidentDto(inc.getId(), inc.getTitle(), inc.getSeverity(), inc.getStatus(),
                inc.getRiskScore(), inc.getConfidence(), entities, inc.getSummary(),
                inc.getCreatedAt(), inc.getUpdatedAt(), inc.getClosedAt(), inc.getVerdict());
    }
}
