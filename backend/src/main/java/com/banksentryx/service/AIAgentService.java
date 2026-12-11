package com.banksentryx.service;

import com.banksentryx.domain.AIAgent;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.AIAgentRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class AIAgentService {

    private final AIAgentRepository repo;
    private final AuditLogger audit;

    public AIAgentService(AIAgentRepository repo, AuditLogger audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Dtos.AgentDto> list() {
        Long tid = TenantContext.requireTenantId();
        return repo.findByTenantIdOrTenantIdIsNull(tid).stream().map(this::toDto).toList();
    }

    public Dtos.AgentDto get(Long id) {
        return toDto(repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ AI agent")));
    }

    @Transactional
    public Dtos.AgentDto create(Dtos.AgentRequest req) {
        Long tid = TenantContext.requireTenantId();
        AIAgent a = AIAgent.builder()
                .tenantId(tid)
                .name(req.name())
                .role(req.role())
                .purpose(req.purpose())
                .toolAllowlistJson(JsonUtil.toJson(req.toolAllowlist() == null ? List.of() : req.toolAllowlist()))
                .tokenBudget(req.tokenBudget() == null ? 4096 : req.tokenBudget())
                .timeoutSec(req.timeoutSec() == null ? 30 : req.timeoutSec())
                .maxSteps(req.maxSteps() == null ? 8 : req.maxSteps())
                .modelVersion(req.modelVersion() == null ? "mock-v1" : req.modelVersion())
                .promptVersion(req.promptVersion() == null ? "v1" : req.promptVersion())
                .enabled(req.enabled() == null ? true : req.enabled())
                .build();
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "AGENT_CREATE", "ai_agent", String.valueOf(a.getId()),
                Map.of("name", a.getName(), "role", a.getRole()));
        return toDto(a);
    }

    @Transactional
    public Dtos.AgentDto update(Long id, Dtos.AgentRequest req) {
        AIAgent a = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ AI agent"));
        if (req.name() != null) a.setName(req.name());
        if (req.role() != null) a.setRole(req.role());
        if (req.purpose() != null) a.setPurpose(req.purpose());
        if (req.toolAllowlist() != null) a.setToolAllowlistJson(JsonUtil.toJson(req.toolAllowlist()));
        if (req.tokenBudget() != null) a.setTokenBudget(req.tokenBudget());
        if (req.timeoutSec() != null) a.setTimeoutSec(req.timeoutSec());
        if (req.maxSteps() != null) a.setMaxSteps(req.maxSteps());
        if (req.modelVersion() != null) a.setModelVersion(req.modelVersion());
        if (req.promptVersion() != null) a.setPromptVersion(req.promptVersion());
        if (req.enabled() != null) a.setEnabled(req.enabled());
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "AGENT_UPDATE", "ai_agent", String.valueOf(a.getId()), Map.of("name", a.getName()));
        return toDto(a);
    }

    @Transactional
    public Dtos.AgentDto toggle(Long id, boolean enabled) {
        AIAgent a = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ AI agent"));
        a.setEnabled(enabled);
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "AGENT_TOGGLE", "ai_agent", String.valueOf(a.getId()), Map.of("enabled", enabled));
        return toDto(a);
    }

    @Transactional
    public void delete(Long id) {
        AIAgent a = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ AI agent"));
        if (a.getTenantId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่สามารถลบ agent ส่วนกลางได้");
        }
        repo.delete(a);
        audit.log(TenantContext.actorName(), "AGENT_DELETE", "ai_agent", String.valueOf(id), Map.of());
    }

    @SuppressWarnings("unchecked")
    public Dtos.AgentDto toDto(AIAgent a) {
        List<String> tools = a.getToolAllowlistJson() == null ? List.of() :
                JsonUtil.fromJson(a.getToolAllowlistJson(), List.class);
        if (tools == null) tools = List.of();
        return new Dtos.AgentDto(a.getId(), a.getName(), a.getRole(), a.getPurpose(), tools,
                a.getTokenBudget(), a.getTimeoutSec(), a.getMaxSteps(), a.getModelVersion(),
                a.getPromptVersion(), a.getEnabled(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
