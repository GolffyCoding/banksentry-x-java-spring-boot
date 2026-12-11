package com.banksentryx.service;

import com.banksentryx.domain.ResponsePolicy;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.ResponsePolicyRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class ResponsePolicyService {

    private final ResponsePolicyRepository repo;
    private final AuditLogger audit;

    public ResponsePolicyService(ResponsePolicyRepository repo, AuditLogger audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Dtos.PolicyDto> list() {
        Long tid = TenantContext.requireTenantId();
        return repo.findByTenantId(tid).stream().map(this::toDto).toList();
    }

    public List<ResponsePolicy> listEnabledForTenant(Long tenantId) {
        return repo.findByTenantIdAndEnabledTrue(tenantId);
    }

    public long countEnabled(Long tenantId) { return repo.countByTenantIdAndEnabledTrue(tenantId); }

    public Dtos.PolicyDto get(Long id) {
        return toDto(findOwned(id));
    }

    @Transactional
    public Dtos.PolicyDto create(Dtos.PolicyRequest req) {
        Long tid = TenantContext.requireTenantId();
        validateLevel(req.level());
        ResponsePolicy p = ResponsePolicy.builder()
                .tenantId(tid)
                .name(req.name())
                .description(req.description())
                .level(req.level())
                .actionType(req.actionType())
                .conditionsJson(req.conditions() == null ? "[]" : JsonUtil.toJson(req.conditions()))
                .autoExecute(req.autoExecute() == null ? false : req.autoExecute())
                .requiresApproval(req.requiresApproval() == null ? requiresApprovalFor(req.level()) : req.requiresApproval())
                .enabled(req.enabled() == null ? true : req.enabled())
                .build();
        p = repo.save(p);
        audit.log(TenantContext.actorName(), "POLICY_CREATE", "response_policy", String.valueOf(p.getId()),
                Map.of("name", p.getName(), "level", p.getLevel(), "actionType", p.getActionType()));
        return toDto(p);
    }

    @Transactional
    public Dtos.PolicyDto update(Long id, Dtos.PolicyRequest req) {
        ResponsePolicy p = findOwned(id);
        if (req.level() != null) { validateLevel(req.level()); p.setLevel(req.level()); }
        if (req.name() != null) p.setName(req.name());
        if (req.description() != null) p.setDescription(req.description());
        if (req.actionType() != null) p.setActionType(req.actionType());
        if (req.conditions() != null) p.setConditionsJson(JsonUtil.toJson(req.conditions()));
        if (req.autoExecute() != null) p.setAutoExecute(req.autoExecute());
        if (req.requiresApproval() != null) {
            // Defense-in-depth: L4 always requires human approval regardless of admin input.
            // The actual enforcement is in ResponseActionService.createInternal (forces PENDING by level),
            // but keep the policy flag consistent so the UI cannot mislead.
            boolean wantsApproval = req.requiresApproval();
            if ("L4".equals(p.getLevel()) && !wantsApproval) {
                wantsApproval = true; // override
            }
            p.setRequiresApproval(wantsApproval);
        }
        // Also: if level was just changed to L4, force requiresApproval=true
        if (req.level() != null && "L4".equals(req.level())) {
            p.setRequiresApproval(true);
            p.setAutoExecute(false);
        }
        if (req.enabled() != null) p.setEnabled(req.enabled());
        p = repo.save(p);
        audit.log(TenantContext.actorName(), "POLICY_UPDATE", "response_policy", String.valueOf(p.getId()), Map.of("name", p.getName()));
        return toDto(p);
    }

    @Transactional
    public Dtos.PolicyDto toggle(Long id, boolean enabled) {
        ResponsePolicy p = findOwned(id);
        p.setEnabled(enabled);
        p = repo.save(p);
        audit.log(TenantContext.actorName(), "POLICY_TOGGLE", "response_policy", String.valueOf(p.getId()), Map.of("enabled", enabled));
        return toDto(p);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(findOwned(id));
        audit.log(TenantContext.actorName(), "POLICY_DELETE", "response_policy", String.valueOf(id), Map.of());
    }

    private void validateLevel(String level) {
        if (level == null || !List.of("L0", "L1", "L2", "L3", "L4").contains(level)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "level ต้องเป็น L0, L1, L2, L3 หรือ L4");
        }
    }

    /** L4 always requires approval regardless of admin choice — AI cannot bypass this. */
    public boolean requiresApprovalFor(String level) {
        return "L4".equals(level);
    }

    private ResponsePolicy findOwned(Long id) {
        ResponsePolicy p = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบนโยบายตอบสนอง"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(p.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return p;
    }

    @SuppressWarnings("unchecked")
    public Dtos.PolicyDto toDto(ResponsePolicy p) {
        List<Dtos.Condition> conds;
        if (p.getConditionsJson() == null || p.getConditionsJson().isBlank()) {
            conds = List.of();
        } else {
            List<Map<String, Object>> raw = JsonUtil.fromJson(p.getConditionsJson(), List.class);
            conds = raw == null ? List.of() : raw.stream()
                    .map(m -> new Dtos.Condition((String) m.get("field"), (String) m.get("operator"), String.valueOf(m.get("value"))))
                    .toList();
        }
        return new Dtos.PolicyDto(p.getId(), p.getName(), p.getDescription(), p.getLevel(), p.getActionType(),
                conds, p.getAutoExecute(), p.getRequiresApproval(), p.getEnabled(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
