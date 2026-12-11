package com.banksentryx.service;

import com.banksentryx.domain.EvidenceRecord;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.EvidenceRepository;
import com.banksentryx.repository.IncidentRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

@Service
public class EvidenceService {

    private final EvidenceRepository repo;
    private final IncidentRepository incidents;
    private final AuditLogger audit;

    public EvidenceService(EvidenceRepository repo, IncidentRepository incidents, AuditLogger audit) {
        this.repo = repo;
        this.incidents = incidents;
        this.audit = audit;
    }

    public List<Dtos.EvidenceDto> list(Long incidentId) {
        verifyIncidentOwned(incidentId);
        return repo.findByIncidentId(incidentId).stream().map(this::toDto).toList();
    }

    @Transactional
    public Dtos.EvidenceDto create(Long incidentId, Dtos.EvidenceRequest req) {
        verifyIncidentOwned(incidentId);
        String contentJson = JsonUtil.toJson(req.content() == null ? Map.of() : req.content());
        EvidenceRecord ev = EvidenceRecord.builder()
                .incidentId(incidentId)
                .type(req.type())
                .contentJson(contentJson)
                .source(req.source() == null ? "analyst" : req.source())
                .hash(sha256(incidentId + "|" + req.type() + "|" + contentJson + "|" + System.currentTimeMillis()))
                .build();
        ev = repo.save(ev);
        audit.log(TenantContext.actorName(), "EVIDENCE_CREATE", "evidence", String.valueOf(ev.getId()),
                Map.of("incidentId", incidentId, "type", ev.getType()));
        return toDto(ev);
    }

    private void verifyIncidentOwned(Long incidentId) {
        var inc = incidents.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ incident"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(inc.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
    }

    @SuppressWarnings("unchecked")
    public Dtos.EvidenceDto toDto(EvidenceRecord e) {
        Map<String, Object> content = e.getContentJson() == null ? Map.of() :
                JsonUtil.fromJson(e.getContentJson(), Map.class);
        if (content == null) content = Map.of();
        return new Dtos.EvidenceDto(e.getId(), e.getIncidentId(), e.getType(), content,
                e.getSource(), e.getCollectedAt(), e.getHash());
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("sha256:");
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return "err"; }
    }
}
