package com.banksentryx.service;

import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.dto.Dtos;
import com.banksentryx.repository.SecurityEventRepository;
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
public class SecurityEventService {

    private final SecurityEventRepository repo;

    public SecurityEventService(SecurityEventRepository repo) {
        this.repo = repo;
    }

    public Dtos.PageResponse<Dtos.EventDto> list(int page, int size, String riskLevel) {
        Long tid = TenantContext.requireTenantId();
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SecurityEvent> p = repo.findByTenantIdOrderByCreatedAtDesc(tid, pr);
        List<Dtos.EventDto> items = p.getContent().stream().map(this::toDto).toList();
        return new Dtos.PageResponse<>(items, new Dtos.PageMeta(p.getTotalElements(), page, size, p.getTotalPages()));
    }

    public Dtos.EventDto get(Long id) {
        return toDto(findOwned(id));
    }

    public List<SecurityEvent> findUnprocessed(Long tenantId) {
        return repo.findByTenantIdAndProcessedFalse(tenantId);
    }

    @Transactional
    public Dtos.EventDto ingest(Dtos.EventIngestRequest req) {
        Long tid = TenantContext.requireTenantId();
        return ingestInternal(tid, req);
    }

    /** Internal ingest that bypasses tenant resolution (used by the event simulator / system actor). */
    @Transactional
    public Dtos.EventDto ingestInternal(Long tenantId, Dtos.EventIngestRequest req) {
        String eventId = "evt_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        SecurityEvent ev = SecurityEvent.builder()
                .tenantId(tenantId)
                .eventId(eventId)
                .eventType(req.eventType())
                .sourceSystem(req.sourceSystem())
                .connectorId(req.connectorId())
                .eventTime(req.eventTime() == null ? Instant.now() : req.eventTime())
                .ingestionTime(Instant.now())
                .entitiesJson(JsonUtil.toJson(req.entities() == null ? List.of() : req.entities()))
                .attributesJson(JsonUtil.toJson(req.attributes() == null ? Map.of() : req.attributes()))
                .schemaVersion("1.0")
                .traceId(req.traceId())
                .processed(false)
                .build();
        ev = repo.save(ev);
        return toDto(ev);
    }

    @Transactional
    public void markProcessed(Long id, BigDecimal riskScore, String riskLevel) {
        markProcessed(id, riskScore, riskLevel, null, List.of());
    }

    @Transactional
    public void markProcessed(Long id, BigDecimal riskScore, String riskLevel,
                              BigDecimal confidence, List<String> evidence) {
        // Internal call from the rule engine — no tenant scoping (engine already scopes by tenantId).
        SecurityEvent ev = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ event"));
        ev.setProcessed(true);
        ev.setRiskScore(riskScore);
        ev.setRiskLevel(riskLevel);
        ev.setRiskConfidence(confidence);
        ev.setRiskEvidenceJson(JsonUtil.toJson(evidence == null ? List.of() : evidence));
        ev.setProcessedAt(Instant.now());
        repo.save(ev);
    }

    public long countSince(Long tenantId, Instant after) {
        return repo.countByTenantIdAndCreatedAtAfter(tenantId, after);
    }

    public long countByLevel(Long tenantId, String level) {
        return repo.countByTenantIdAndRiskLevel(tenantId, level);
    }

    public long countAll(Long tenantId) {
        return repo.countByTenantId(tenantId);
    }

    public long countByTypes(Long tenantId, List<String> eventTypes) {
        return repo.countByTenantIdAndEventTypeIn(tenantId, eventTypes);
    }

    public long countHighRiskByTypes(Long tenantId, List<String> eventTypes) {
        return repo.countByTenantIdAndEventTypeInAndRiskLevelIn(tenantId, eventTypes, List.of("HIGH", "CRITICAL"));
    }

    public long countPending(Long tenantId) { return repo.countByTenantIdAndProcessedFalse(tenantId); }

    public long countProcessedSince(Long tenantId, Instant since) {
        return repo.countByTenantIdAndProcessedTrueAndProcessedAtGreaterThanEqual(tenantId, since);
    }

    public double detectionLatencyP95Ms(Long tenantId, Instant since) {
        Double value = repo.detectionLatencyP95Ms(tenantId, since);
        return value == null ? 0 : value;
    }

    private SecurityEvent findOwned(Long id) {
        SecurityEvent ev = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ event"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(ev.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return ev;
    }

    @SuppressWarnings("unchecked")
    public Dtos.EventDto toDto(SecurityEvent ev) {
        List<Map<String, Object>> entities = ev.getEntitiesJson() == null ? List.of() :
                JsonUtil.fromJson(ev.getEntitiesJson(), List.class);
        Map<String, Object> attrs = ev.getAttributesJson() == null ? Map.of() :
                JsonUtil.fromJson(ev.getAttributesJson(), Map.class);
        if (entities == null) entities = List.of();
        if (attrs == null) attrs = Map.of();
        List<String> evidence = ev.getRiskEvidenceJson() == null ? List.of() : JsonUtil.fromJson(ev.getRiskEvidenceJson(), List.class);
        if (evidence == null) evidence = List.of();
        return new Dtos.EventDto(ev.getId(), ev.getEventId(), ev.getEventType(), ev.getSourceSystem(),
                ev.getConnectorId(), ev.getEventTime(), ev.getIngestionTime(),
                entities, attrs, ev.getRiskScore(), ev.getRiskLevel(), ev.getRiskConfidence(), evidence, ev.getProcessed(),
                ev.getTraceId(), ev.getSchemaVersion(), ev.getCreatedAt());
    }
}
