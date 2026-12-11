package com.banksentryx.service;

import com.banksentryx.domain.AIAgent;
import com.banksentryx.domain.AISession;
import com.banksentryx.domain.Incident;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.AIAgentRepository;
import com.banksentryx.repository.AISessionRepository;
import com.banksentryx.repository.IncidentRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Simulated AI investigation service. Honours the agent's tool allowlist:
 * only tools listed in the allowlist may be referenced in the answer.
 * The LLM is mock — no external provider — but the policy boundary is real.
 */
@Service
public class AIInvestigationService {

    private final AISessionRepository sessions;
    private final AIAgentRepository agents;
    private final IncidentRepository incidents;
    private final EvidenceService evidence;
    private final ThreatIntelService threatIntel;
    private final AuditLogger audit;

    public AIInvestigationService(AISessionRepository sessions, AIAgentRepository agents,
                                  IncidentRepository incidents, EvidenceService evidence,
                                  ThreatIntelService threatIntel, AuditLogger audit) {
        this.sessions = sessions;
        this.agents = agents;
        this.incidents = incidents;
        this.evidence = evidence;
        this.threatIntel = threatIntel;
        this.audit = audit;
    }

    public List<Dtos.AISessionDto> listSessions() {
        Long tid = TenantContext.requireTenantId();
        return sessions.findByTenantIdOrderByCreatedAtDesc(tid).stream().map(this::toDto).toList();
    }

    public List<Dtos.AISessionDto> listByIncident(Long incidentId) {
        verifyIncidentOwned(incidentId);
        return sessions.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream().map(this::toDto).toList();
    }

    @Transactional
    public Dtos.AIAskResponse ask(Dtos.AIAskRequest req) {
        Long tid = TenantContext.requireTenantId();
        Incident inc = incidents.findById(req.incidentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ incident"));
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(inc.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        AIAgent agent = req.agentId() == null
                ? agents.findByEnabledTrue().stream().findFirst()
                    .orElseThrow(() -> new ResponseResponseStatusException("ไม่มี AI agent ที่เปิดใช้งาน"))
                : agents.findById(req.agentId())
                    .orElseThrow(() -> new ResponseResponseStatusException("ไม่พบ AI agent"));
        if (!Boolean.TRUE.equals(agent.getEnabled())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AI agent ถูกปิดใช้งาน");
        }

        @SuppressWarnings("unchecked")
        List<String> allowlist = agent.getToolAllowlistJson() == null ? List.of() :
                JsonUtil.fromJson(agent.getToolAllowlistJson(), List.class);
        if (allowlist == null) allowlist = List.of();

        // Build a synthesized answer from real data (no LLM call) but only with allowed tools
        StringBuilder answer = new StringBuilder();
        List<String> toolsUsed = new ArrayList<>();
        answer.append("【").append(agent.getName()).append("】 วิเคราะห์ Incident #").append(inc.getId())
              .append(" (").append(inc.getSeverity()).append(")\n\n");
        answer.append("บทสรุป: ").append(inc.getSummary() == null ? "—" : inc.getSummary()).append("\n");
        answer.append("Risk Score: ").append(inc.getRiskScore()).append(" | Confidence: ").append(inc.getConfidence()).append("\n\n");

        if (allowlist.contains("evidence.read") || allowlist.contains("evidence.*")) {
            var evList = evidence.list(inc.getId());
            answer.append("หลักฐานที่เก็บรวบรวม: ").append(evList.size()).append(" รายการ\n");
            toolsUsed.add("evidence.read");
        } else {
            answer.append("(เครื่องมือ evidence.read ไม่ได้รับอนุญาต — ข้ามการอ่านหลักฐาน)\n");
        }

        if (allowlist.contains("threatintel.lookup") || allowlist.contains("threatintel.*")) {
            answer.append("ค้นหา Threat Intelligence สำหรับ entity ที่เกี่ยวข้อง...\n");
            toolsUsed.add("threatintel.lookup");
        }

        if (allowlist.contains("incident.read") || allowlist.contains("incident.*")) {
            answer.append("แนะนำให้ตรวจสอบ timeline ของ event และ entity relationship ก่อนตัดสินใจตอบสนอง\n");
            toolsUsed.add("incident.read");
        }

        // AI must NEVER directly invoke actions
        answer.append("\nหมายเหตุ: AI เสนอการวิเคราะห์เท่านั้น ไม่มีอำนาจสั่ง execute action โดยตรง การตอบสนองต้องผ่าน Policy Engine เสมอ\n");

        int tokenUsed = Math.min(agent.getTokenBudget(), answer.length() / 4);

        AISession sess = AISession.builder()
                .tenantId(tid)
                .incidentId(inc.getId())
                .agentId(agent.getId())
                .status("COMPLETED")
                .messagesJson(JsonUtil.toJson(List.of(
                        Map.of("role", "user", "content", req.question() == null ? "" : req.question(), "ts", Instant.now().toString()),
                        Map.of("role", "assistant", "content", answer.toString(), "ts", Instant.now().toString())
                )))
                .tokenUsed(tokenUsed)
                .build();
        sess = sessions.save(sess);

        audit.log(agent.getName(), "AI_INVESTIGATION", "ai_session", String.valueOf(sess.getId()),
                Map.of("incidentId", inc.getId(), "toolsUsed", toolsUsed, "tokenUsed", tokenUsed));

        return new Dtos.AIAskResponse(sess.getId(), answer.toString(), tokenUsed, toolsUsed);
    }

    private void verifyIncidentOwned(Long incidentId) {
        if (incidentId == null) return;
        Incident inc = incidents.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ incident"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(inc.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
    }

    @SuppressWarnings("unchecked")
    public Dtos.AISessionDto toDto(AISession s) {
        List<Map<String, Object>> msgs = s.getMessagesJson() == null ? List.of() :
                JsonUtil.fromJson(s.getMessagesJson(), List.class);
        if (msgs == null) msgs = List.of();
        return new Dtos.AISessionDto(s.getId(), s.getIncidentId(), s.getAgentId(), s.getStatus(),
                msgs, s.getTokenUsed(), s.getCreatedAt(), s.getUpdatedAt());
    }

    /** Local helper exception to avoid the verbose new ResponseStatusException(...) above. */
    private static final class ResponseResponseStatusException extends ResponseStatusException {
        ResponseResponseStatusException(String reason) { super(HttpStatus.BAD_REQUEST, reason); }
    }
}
