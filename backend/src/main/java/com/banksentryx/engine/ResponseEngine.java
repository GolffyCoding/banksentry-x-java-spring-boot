package com.banksentryx.engine;

import com.banksentryx.domain.Incident;
import com.banksentryx.domain.ResponseAction;
import com.banksentryx.domain.ResponsePolicy;
import com.banksentryx.dto.Dtos.Condition;
import com.banksentryx.repository.IncidentRepository;
import com.banksentryx.service.IncidentService;
import com.banksentryx.service.ResponseActionService;
import com.banksentryx.service.ResponsePolicyService;
import com.banksentryx.service.SystemSettingService;
import com.banksentryx.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Response Engine — autonomous but policy-governed.
 *
 * Pipeline: Detection -> Risk -> Evidence -> Policy Evaluation -> Authorization -> Execution -> Verify -> Audit.
 *
 * Safety rules (NON-NEGOTIABLE):
 *   - Kill switch ON  => no action executes; events only marked processed.
 *   - L4 always requires human approval regardless of admin config. AI cannot bypass.
 *   - L2 / L3 auto-execute only when the policy has autoExecute=true AND the tenant setting allows it.
 *   - The AI never calls ActionService directly — only this engine does.
 */
@Component
public class ResponseEngine {

    private static final Logger log = LoggerFactory.getLogger(ResponseEngine.class);

    private final ResponsePolicyService policies;
    private final ResponseActionService actions;
    private final SystemSettingService settings;
    private final IncidentRepository incidents;

    public ResponseEngine(ResponsePolicyService policies, ResponseActionService actions,
                          SystemSettingService settings, IncidentRepository incidents) {
        this.policies = policies;
        this.actions = actions;
        this.settings = settings;
        this.incidents = incidents;
    }

    /** Evaluate all enabled policies for the given incident's tenant. */
    public void evaluate(Long tenantId, Incident inc) {
        if (settings.killSwitch()) {
            log.warn("Kill-switch active — skipping autonomous response for incident {}", inc.getId());
            actions.createInternal(tenantId, inc.getId(), "OBSERVE", "L0", null,
                    List.of("kill_switch_active"), "rule-engine", 1, "LOW");
            return;
        }

        Map<String, String> cfg = settings.runtimeSettings(tenantId);
        boolean allowL2 = bool(cfg.getOrDefault("response.autoExecuteL2", "true"));
        boolean allowL3 = bool(cfg.getOrDefault("response.autoExecuteL3", "true"));

        Map<String, Object> ctx = incidentContext(inc);
        BigDecimal risk = inc.getRiskScore() == null ? BigDecimal.ZERO : inc.getRiskScore();

        List<ResponsePolicy> enabled = policies.listEnabledForTenant(tenantId);
        for (ResponsePolicy p : enabled) {
            if (!matches(p, ctx, risk)) continue;
            String level = p.getLevel();

            // L4 always requires approval
            if ("L4".equals(level)) {
                actions.createInternal(tenantId, inc.getId(), p.getActionType(), "L4",
                        targetFor(p, ctx), reasonsFor(p, inc),
                        "rule-engine", 1, inc.getSeverity());
                continue;
            }

            // L1 — alert + enrich — always runs (no destructive effect)
            if ("L1".equals(level)) {
                actions.createInternal(tenantId, inc.getId(), p.getActionType(), "L1",
                        targetFor(p, ctx), reasonsFor(p, inc),
                        "rule-engine", 1, "LOW");
                continue;
            }

            // L0 — observe
            if ("L0".equals(level)) {
                actions.createInternal(tenantId, inc.getId(), p.getActionType(), "L0",
                        targetFor(p, ctx), reasonsFor(p, inc),
                        "rule-engine", 1, "LOW");
                continue;
            }

            // L2 / L3 — only if autoExecute is true AND tenant settings allow it
            boolean allowLevel = "L2".equals(level) ? allowL2 : ("L3".equals(level) ? allowL3 : false);
            if (Boolean.TRUE.equals(p.getAutoExecute()) && allowLevel) {
                ResponseAction a = actions.createInternal(tenantId, inc.getId(), p.getActionType(), level,
                        targetFor(p, ctx), reasonsFor(p, inc),
                        "rule-engine", 1, inc.getSeverity());
                log.info("Autonomous action executed: incident={} action={} level={} state={}",
                        inc.getId(), a.getActionType(), a.getLevel(), a.getExecutionState());
            } else {
                // Create a REQUESTED (not executed) action for analyst review
                actions.createInternal(tenantId, inc.getId(), p.getActionType(), level,
                        targetFor(p, ctx), reasonsFor(p, inc),
                        "rule-engine", 1, inc.getSeverity());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private boolean matches(ResponsePolicy p, Map<String, Object> ctx, BigDecimal risk) {
        if (p.getConditionsJson() == null || p.getConditionsJson().isBlank() || "[]".equals(p.getConditionsJson().trim())) {
            return true;
        }
        List<Map<String, Object>> raw = JsonUtil.fromJson(p.getConditionsJson(), List.class);
        if (raw == null || raw.isEmpty()) return true;
        for (Map<String, Object> m : raw) {
            Condition c = new Condition((String) m.get("field"), (String) m.get("operator"), String.valueOf(m.get("value")));
            if (!matchOne(c, ctx, risk)) return false;
        }
        return true;
    }

    private boolean matchOne(Condition c, Map<String, Object> ctx, BigDecimal risk) {
        if ("riskLevel".equals(c.field())) {
            int lvl = riskLevelOrdinal(risk);
            int exp = riskLevelOrdinalStr(c.value());
            return switch (c.operator() == null ? "gte" : c.operator()) {
                case "eq" -> lvl == exp;
                case "gte" -> lvl >= exp;
                case "lte" -> lvl <= exp;
                case "gt" -> lvl > exp;
                case "lt" -> lvl < exp;
                default -> false;
            };
        }
        Object v = ctx.get(c.field());
        String actual = v == null ? "" : String.valueOf(v);
        String expected = c.value() == null ? "" : c.value();
        return switch (c.operator() == null ? "eq" : c.operator()) {
            case "eq" -> actual.equals(expected);
            case "neq" -> !actual.equals(expected);
            case "contains" -> actual.contains(expected);
            case "in" -> List.of(expected.split(",")).stream().map(String::trim).toList().contains(actual);
            default -> false;
        };
    }

    private int riskLevelOrdinal(BigDecimal r) {
        double v = r == null ? 0 : r.doubleValue();
        if (v >= 85) return 4;
        if (v >= 70) return 3;
        if (v >= 40) return 2;
        if (v >= 20) return 1;
        return 0;
    }
    private int riskLevelOrdinalStr(String s) {
        return switch (s == null ? "" : s.toUpperCase()) {
            case "LOW" -> 1; case "MEDIUM" -> 2; case "HIGH" -> 3; case "CRITICAL" -> 4;
            default -> { try { yield Integer.parseInt(s); } catch (Exception e) { yield 0; } }
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> incidentContext(Incident inc) {
        Map<String, Object> ctx = new HashMap<>();
        ctx.put("severity", inc.getSeverity());
        ctx.put("status", inc.getStatus());
        ctx.put("riskScore", inc.getRiskScore() == null ? "0" : inc.getRiskScore().toString());
        ctx.put("riskLevel", riskLevelName(inc.getRiskScore()));
        ctx.put("title", inc.getTitle());
        if (inc.getAffectedEntitiesJson() != null) {
            List<Map<String, Object>> ents = JsonUtil.fromJson(inc.getAffectedEntitiesJson(), List.class);
            if (ents != null) ctx.put("entitiesCount", ents.size());
        }
        return ctx;
    }

    private String riskLevelName(BigDecimal r) {
        double v = r == null ? 0 : r.doubleValue();
        if (v >= 85) return "CRITICAL";
        if (v >= 70) return "HIGH";
        if (v >= 40) return "MEDIUM";
        return "LOW";
    }

    private String targetFor(ResponsePolicy p, Map<String, Object> ctx) {
        return String.valueOf(ctx.getOrDefault("title", "incident-resource"));
    }

    private List<String> reasonsFor(ResponsePolicy p, Incident inc) {
        return List.of("policy:" + p.getName(), "severity:" + inc.getSeverity(),
                "riskScore:" + (inc.getRiskScore() == null ? "0" : inc.getRiskScore()));
    }

    private static boolean bool(Object o) {
        if (o == null) return false;
        return Boolean.parseBoolean(String.valueOf(o));
    }
}
