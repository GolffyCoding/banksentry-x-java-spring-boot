package com.banksentryx.controller;

import com.banksentryx.config.AppProperties;
import com.banksentryx.config.ApiPerformanceTracker;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.engine.EventSimulator;
import com.banksentryx.engine.RuleEngine;
import com.banksentryx.security.TenantContext;
import com.banksentryx.service.SystemSettingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * System administration endpoints — Kill Switch, simulator control, runtime metrics.
 * Mutating endpoints restricted to TENANT_ADMIN / SUPER_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AppProperties props;
    private final SystemSettingService settings;
    private final EventSimulator simulator;
    private final RuleEngine ruleEngine;
    private final AuditLogger audit;
    private final ApiPerformanceTracker performance;

    public AdminController(AppProperties props, SystemSettingService settings,
                           EventSimulator simulator, RuleEngine ruleEngine, AuditLogger audit,
                           ApiPerformanceTracker performance) {
        this.props = props;
        this.settings = settings;
        this.simulator = simulator;
        this.ruleEngine = ruleEngine;
        this.audit = audit;
        this.performance = performance;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "killSwitch", props.isKillSwitch(),
                "simulatorEnabled", props.getEventSimulator().isEnabled(),
                "simulatorIntervalMs", props.getEventSimulator().getIntervalMs(),
                "eventsGenerated", simulator.generatedCount(),
                "eventsProcessed", ruleEngine.totalProcessed(),
                "timestamp", Instant.now().toString()
        );
    }

    @GetMapping("/performance")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN','SOC_ANALYST')")
    public Map<String, Object> performance() {
        ApiPerformanceTracker.Snapshot snapshot = performance.snapshot();
        return Map.of(
                "measurementWindow", "ตั้งแต่เริ่มโปรเซส; p50/p95 ใช้หน้าต่างคำขอล่าสุดไม่เกิน 1,000 รายการ",
                "requestCount", snapshot.requestCount(),
                "serverErrorCount", snapshot.serverErrorCount(),
                "rollingSampleCount", snapshot.rollingSampleCount(),
                "p50Ms", snapshot.p50Ms(),
                "p95Ms", snapshot.p95Ms(),
                "observedAvailabilityPercent", snapshot.observedAvailabilityPercent(),
                "processUptimeSeconds", snapshot.processUptimeSeconds(),
                "targets", Map.of("apiLatencyP95Ms", 300, "streamDetectionLatencyP95Ms", 5000)
        );
    }

    @PostMapping("/kill-switch")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Map<String, Object> setKillSwitch(@RequestBody Dtos.ToggleRequest req) {
        boolean prev = props.isKillSwitch();
        props.setKillSwitch(req.enabled());
        audit.log(TenantContext.actorName(), "KILL_SWITCH_TOGGLE", "system", "global",
                Map.of("previous", prev, "current", req.enabled()));
        return Map.of("killSwitch", props.isKillSwitch(), "previous", prev, "changedAt", Instant.now().toString());
    }

    @PostMapping("/simulator")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Map<String, Object> setSimulator(@RequestBody Dtos.ToggleRequest req) {
        props.getEventSimulator().setEnabled(req.enabled());
        audit.log(TenantContext.actorName(), "SIMULATOR_TOGGLE", "system", "global",
                Map.of("enabled", req.enabled()));
        return Map.of("simulatorEnabled", props.getEventSimulator().isEnabled());
    }

    @PostMapping("/simulator/burst")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN','SOC_ANALYST')")
    public Map<String, Object> burst(@RequestParam(defaultValue = "10") int count) {
        int n = 0;
        // Generate for the current tenant only (requires auth context)
        Long tid = TenantContext.requireTenantId();
        for (int i = 0; i < count; i++) {
            try { simulator.generateFor(tid); n++; } catch (Exception ignored) {}
        }
        return Map.of("generated", n, "tenantId", tid);
    }
}
