package com.banksentryx.service;

import com.banksentryx.domain.ThreatIntel;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.ThreatIntelRepository;
import com.banksentryx.security.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ThreatIntelService {

    private final ThreatIntelRepository repo;
    private final AuditLogger audit;

    public ThreatIntelService(ThreatIntelRepository repo, AuditLogger audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Dtos.ThreatIntelDto> list() {
        Long tid = TenantContext.requireTenantId();
        return repo.findByTenantIdOrTenantIdIsNull(tid).stream().map(this::toDto).toList();
    }

    public Dtos.ThreatIntelDto get(Long id) {
        return toDto(repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ threat intel")));
    }

    @Transactional
    public Dtos.ThreatIntelDto create(Dtos.ThreatIntelRequest req) {
        Long tid = TenantContext.requireTenantId();
        ThreatIntel t = ThreatIntel.builder()
                .tenantId(tid)
                .indicatorType(req.indicatorType())
                .indicatorValue(req.indicatorValue())
                .reputation(req.reputation() == null ? "SUSPICIOUS" : req.reputation())
                .source(req.source() == null ? "manual" : req.source())
                .confidence(req.confidence() == null ? new BigDecimal("0.50") : req.confidence())
                .expiresAt(req.expiresAt())
                .license(req.license())
                .build();
        t = repo.save(t);
        audit.log(TenantContext.actorName(), "THREATINTEL_CREATE", "threat_intel", String.valueOf(t.getId()),
                Map.of("type", t.getIndicatorType(), "value", t.getIndicatorValue()));
        return toDto(t);
    }

    @Transactional
    public void delete(Long id) {
        repo.deleteById(id);
        audit.log(TenantContext.actorName(), "THREATINTEL_DELETE", "threat_intel", String.valueOf(id), Map.of());
    }

    /** Lookup used by the rule engine: returns reputation for an indicator value. */
    public Optional<ThreatIntel> lookup(String type, String value) {
        return repo.findByIndicatorTypeAndIndicatorValue(type, value);
    }

    public Dtos.ThreatIntelDto toDto(ThreatIntel t) {
        return new Dtos.ThreatIntelDto(t.getId(), t.getIndicatorType(), t.getIndicatorValue(),
                t.getReputation(), t.getSource(), t.getConfidence(), t.getFirstSeen(),
                t.getLastSeen(), t.getExpiresAt(), t.getLicense());
    }
}
