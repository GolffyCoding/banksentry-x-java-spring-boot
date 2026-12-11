package com.banksentryx.engine;

import com.banksentryx.domain.DetectionRule;
import com.banksentryx.domain.Incident;
import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.dto.Dtos.Condition;
import com.banksentryx.repository.IncidentEventRepository;
import com.banksentryx.repository.TenantRepository;
import com.banksentryx.service.DetectionRuleService;
import com.banksentryx.service.IncidentService;
import com.banksentryx.service.SecurityEventService;
import com.banksentryx.service.ThreatIntelService;
import com.banksentryx.service.SystemSettingService;
import com.banksentryx.domain.IncidentEvent;
import com.banksentryx.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rule Engine — scheduled sweep over unprocessed events.
 * For each event:
 *   1. Compute risk score (RiskScorer).
 *   2. Evaluate every enabled detection rule whose eventType matches.
 *   3. If any rule matches (or risk crosses the auto-incident threshold), create an incident.
 *   4. Mark the event as processed.
 * Honours the kill-switch: if kill-switch is on, the engine marks events as processed without creating incidents.
 */
@Component
public class RuleEngine {

    private static final Logger log = LoggerFactory.getLogger(RuleEngine.class);

    private final SecurityEventService events;
    private final DetectionRuleService rules;
    private final IncidentService incidents;
    private final IncidentEventRepository incidentEvents;
    private final RiskScorer riskScorer;
    private final ThreatIntelService threatIntel;
    private final SystemSettingService settings;
    private final TenantRepository tenants;
    private final ResponseEngine responseEngine;
    private final AtomicInteger processedCount = new AtomicInteger(0);

    public RuleEngine(SecurityEventService events, DetectionRuleService rules, IncidentService incidents,
                      IncidentEventRepository incidentEvents, RiskScorer riskScorer,
                      ThreatIntelService threatIntel, SystemSettingService settings,
                      TenantRepository tenants, ResponseEngine responseEngine) {
        this.events = events;
        this.rules = rules;
        this.incidents = incidents;
        this.incidentEvents = incidentEvents;
        this.riskScorer = riskScorer;
        this.threatIntel = threatIntel;
        this.settings = settings;
        this.tenants = tenants;
        this.responseEngine = responseEngine;
    }

    @Scheduled(fixedDelayString = "${app.rule-engine.interval-ms:1000}",
               initialDelayString = "${app.rule-engine.interval-ms:1000}")
    public void sweep() {
        tenants.findAll().forEach(t -> {
            try { processTenant(t.getId()); }
            catch (Exception e) { log.warn("RuleEngine tenant={} error: {}", t.getId(), e.getMessage()); }
        });
    }

    public int processTenant(Long tenantId) {
        boolean kill = settings.killSwitch();
        Map<String, String> cfg = settings.runtimeSettings(tenantId);
        double autoThreshold = num(cfg.getOrDefault("detection.autoCreateIncidentThreshold", "60"));

        List<SecurityEvent> unprocessed = events.findUnprocessed(tenantId);
        if (unprocessed.isEmpty()) return 0;

        int n = 0;
        for (SecurityEvent ev : unprocessed) {
            if (kill) {
                events.markProcessed(ev.getId(), null, null, null,
                        List.of("เหตุการณ์ถูกบันทึกไว้ แต่ไม่ได้ประเมินความเสี่ยงเนื่องจาก Kill Switch"));
                continue;
            }
            enrichWithThreatIntel(ev);
            RiskScorer.RiskResult risk = riskScorer.score(ev);
            List<DetectionRule> rulesForType = rules.listEnabledForTenant(tenantId).stream()
                    .filter(r -> "*".equals(r.getEventType()) || r.getEventType().equals(ev.getEventType()))
                    .toList();

            DetectionRule matched = null;
            for (DetectionRule r : rulesForType) {
                List<Condition> conds = rulesMatched(r);
                if (rules.matchAll(conds, extractAttrs(ev))) {
                    matched = r;
                    break;
                }
            }

            boolean shouldCreateIncident = matched != null || risk.score().doubleValue() >= autoThreshold;
            if (shouldCreateIncident) {
                String title = matched != null
                        ? "[" + matched.getName() + "] " + ev.getEventType()
                        : "[Risk " + risk.level() + "] " + ev.getEventType();
                String severity = matched != null ? matched.getSeverity() : risk.level();
                List<Map<String, Object>> ents = extractEntities(ev);
                String ruleExplanation = matched == null ? "พบคะแนนคัดกรองถึงเกณฑ์เปิดเหตุการณ์"
                        : "เข้าเงื่อนไขกฎ “" + matched.getName() + "”";
                String summary = "คะแนนคัดกรองเบื้องต้น " + risk.score() + "/100 · ระดับ " + risk.level()
                        + " · ความเชื่อมั่น " + risk.confidence().multiply(new BigDecimal("100")).setScale(0, java.math.RoundingMode.HALF_UP)
                        + "% · เหตุผล: " + String.join("; ", risk.evidence()) + " · " + ruleExplanation;
                Incident inc = incidents.createInternal(tenantId, title, severity, risk.score(),
                        risk.confidence(), ents, summary);
                incidentEvents.save(IncidentEvent.builder().incidentId(inc.getId()).eventId(ev.getId()).build());
                responseEngine.evaluate(tenantId, inc);
            }
            events.markProcessed(ev.getId(), risk.score(), risk.level(), risk.confidence(), risk.evidence());
            n++;
        }
        processedCount.addAndGet(n);
        if (n > 0) log.info("RuleEngine tenant={} processed={} incidents-created-from-sweep", tenantId, n);
        return n;
    }

    public int totalProcessed() { return processedCount.get(); }

    @SuppressWarnings("unchecked")
    private List<Condition> rulesMatched(DetectionRule r) {
        if (r.getConditionsJson() == null || r.getConditionsJson().isBlank()) return List.of();
        List<Map<String, Object>> raw = JsonUtil.fromJson(r.getConditionsJson(), List.class);
        if (raw == null) return List.of();
        return raw.stream()
                .map(m -> new Condition((String) m.get("field"), (String) m.get("operator"), String.valueOf(m.get("value"))))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractAttrs(SecurityEvent ev) {
        Map<String, Object> a = ev.getAttributesJson() == null ? Map.of() : JsonUtil.fromJson(ev.getAttributesJson(), Map.class);
        return a == null ? new HashMap<>() : a;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractEntities(SecurityEvent ev) {
        List<Map<String, Object>> e = ev.getEntitiesJson() == null ? List.of() : JsonUtil.fromJson(ev.getEntitiesJson(), List.class);
        return e == null ? List.of() : e;
    }

    /** Enrich attributes with a threatMatched flag if any entity (IP / wallet) appears in threat intel. */
    private void enrichWithThreatIntel(SecurityEvent ev) {
        try {
            List<Map<String, Object>> ents = extractEntities(ev);
            Map<String, Object> attrs = new HashMap<>(extractAttrs(ev));
            boolean hit = false;
            for (Map<String, Object> e : ents) {
                String type = String.valueOf(e.getOrDefault("type", ""));
                String ref = String.valueOf(e.getOrDefault("reference", ""));
                if (("ip".equalsIgnoreCase(type) || "wallet".equalsIgnoreCase(type))) {
                    Optional<?> ti = threatIntel.lookup("ip".equalsIgnoreCase(type) ? "IP" : "WALLET", ref);
                    if (ti.isPresent()) {
                        hit = true;
                        attrs.put("threatMatched", true);
                        attrs.put("threatReference", ref);
                        break;
                    }
                }
            }
            if (hit) {
                ev.setAttributesJson(JsonUtil.toJson(attrs));
            }
        } catch (Exception ignored) {}
    }

    private static double num(Object o) {
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return 0; }
    }
}
