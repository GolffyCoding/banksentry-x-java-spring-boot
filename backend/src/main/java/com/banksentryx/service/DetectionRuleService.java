package com.banksentryx.service;

import com.banksentryx.domain.DetectionRule;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.DetectionRuleRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class DetectionRuleService {

    private final DetectionRuleRepository repo;
    private final AuditLogger audit;

    public DetectionRuleService(DetectionRuleRepository repo, AuditLogger audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Dtos.RuleDto> list() {
        Long tid = TenantContext.requireTenantId();
        return repo.findByTenantId(tid).stream().map(this::toDto).toList();
    }

    public List<DetectionRule> listEnabledForTenant(Long tenantId) {
        return repo.findByTenantIdAndEnabledTrueOrderByPriorityAsc(tenantId);
    }

    public Dtos.RuleDto get(Long id) {
        return toDto(findOwned(id));
    }

    @Transactional
    public Dtos.RuleDto create(Dtos.RuleRequest req) {
        Long tid = TenantContext.requireTenantId();
        DetectionRule r = DetectionRule.builder()
                .tenantId(tid)
                .name(req.name())
                .description(req.description())
                .eventType(req.eventType())
                .conditionsJson(JsonUtil.toJson(req.conditions()))
                .severity(req.severity() == null ? "MEDIUM" : req.severity())
                .enabled(req.enabled() == null ? true : req.enabled())
                .priority(req.priority() == null ? 100 : req.priority())
                .version(1)
                .build();
        r = repo.save(r);
        audit.log(TenantContext.actorName(), "RULE_CREATE", "detection_rule", String.valueOf(r.getId()),
                Map.of("name", r.getName(), "eventType", r.getEventType()));
        return toDto(r);
    }

    @Transactional
    public Dtos.RuleDto update(Long id, Dtos.RuleRequest req) {
        DetectionRule r = findOwned(id);
        if (req.name() != null) r.setName(req.name());
        if (req.description() != null) r.setDescription(req.description());
        if (req.eventType() != null) r.setEventType(req.eventType());
        if (req.conditions() != null) r.setConditionsJson(JsonUtil.toJson(req.conditions()));
        if (req.severity() != null) r.setSeverity(req.severity());
        if (req.priority() != null) r.setPriority(req.priority());
        if (req.enabled() != null) r.setEnabled(req.enabled());
        r.setVersion(r.getVersion() + 1);
        r = repo.save(r);
        audit.log(TenantContext.actorName(), "RULE_UPDATE", "detection_rule", String.valueOf(r.getId()),
                Map.of("name", r.getName(), "version", r.getVersion()));
        return toDto(r);
    }

    @Transactional
    public Dtos.RuleDto toggle(Long id, boolean enabled) {
        DetectionRule r = findOwned(id);
        r.setEnabled(enabled);
        r = repo.save(r);
        audit.log(TenantContext.actorName(), "RULE_TOGGLE", "detection_rule", String.valueOf(r.getId()), Map.of("enabled", enabled));
        return toDto(r);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(findOwned(id));
        audit.log(TenantContext.actorName(), "RULE_DELETE", "detection_rule", String.valueOf(id), Map.of());
    }

    /** Simulate the rule against a synthetic event payload (no DB write). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> simulate(Long id, Map<String, Object> fakeAttributes) {
        DetectionRule r = findOwned(id);
        List<Dtos.Condition> conds = JsonUtil.fromJson(r.getConditionsJson(), List.class) == null ? List.of() :
                ((List<Map<String, Object>>) JsonUtil.fromJson(r.getConditionsJson(), List.class))
                        .stream().map(m -> new Dtos.Condition((String) m.get("field"), (String) m.get("operator"), String.valueOf(m.get("value")))).toList();
        boolean matched = matchAll(conds, fakeAttributes);
        return Map.of(
                "ruleId", r.getId(),
                "ruleName", r.getName(),
                "matched", matched,
                "severity", r.getSeverity(),
                "evaluatedConditions", conds.size(),
                "inputAttributes", fakeAttributes == null ? Map.of() : fakeAttributes
        );
    }

    public boolean matchAll(List<Dtos.Condition> conditions, Map<String, Object> attrs) {
        if (conditions == null || conditions.isEmpty()) return false;
        if (attrs == null) return false;
        for (Dtos.Condition c : conditions) {
            if (!matchOne(c, attrs)) return false;
        }
        return true;
    }

    private boolean matchOne(Dtos.Condition c, Map<String, Object> attrs) {
        Object raw = attrs.get(c.field());
        String actual = raw == null ? "" : String.valueOf(raw);
        String expected = c.value() == null ? "" : c.value();
        return switch (c.operator() == null ? "eq" : c.operator()) {
            case "eq" -> actual.equals(expected);
            case "neq" -> !actual.equals(expected);
            case "contains" -> actual.contains(expected);
            case "not_contains" -> !actual.contains(expected);
            case "gt" -> toNum(actual) > toNum(expected);
            case "gte" -> toNum(actual) >= toNum(expected);
            case "lt" -> toNum(actual) < toNum(expected);
            case "lte" -> toNum(actual) <= toNum(expected);
            case "in" -> java.util.Arrays.stream(expected.split(",")).map(String::trim).toList().contains(actual);
            case "regex" -> actual.matches(expected);
            default -> false;
        };
    }

    private double toNum(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    private DetectionRule findOwned(Long id) {
        DetectionRule r = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบกฎการตรวจจับ"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(r.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return r;
    }

    @SuppressWarnings("unchecked")
    public Dtos.RuleDto toDto(DetectionRule r) {
        List<Dtos.Condition> conds;
        if (r.getConditionsJson() == null || r.getConditionsJson().isBlank()) {
            conds = List.of();
        } else {
            List<Map<String, Object>> raw = JsonUtil.fromJson(r.getConditionsJson(), List.class);
            conds = raw == null ? List.of() : raw.stream()
                    .map(m -> new Dtos.Condition((String) m.get("field"), (String) m.get("operator"), String.valueOf(m.get("value"))))
                    .toList();
        }
        return new Dtos.RuleDto(r.getId(), r.getName(), r.getDescription(), r.getEventType(),
                conds, r.getSeverity(), r.getEnabled(), r.getPriority(), r.getVersion(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
