package com.banksentryx.service;

import com.banksentryx.config.AppProperties;
import com.banksentryx.config.ApiPerformanceTracker;
import com.banksentryx.dto.Dtos;
import com.banksentryx.security.TenantContext;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final SecurityEventService events;
    private final IncidentService incidents;
    private final ResponseActionService actions;
    private final SystemSettingService settings;
    private final AppProperties props;
    private final ResponsePolicyService policies;
    private final SecurityLabService securityLab;
    private final ApiPerformanceTracker performance;

    public DashboardService(SecurityEventService events, IncidentService incidents,
                            ResponseActionService actions, SystemSettingService settings,
                            AppProperties props, ResponsePolicyService policies,
                            SecurityLabService securityLab, ApiPerformanceTracker performance) {
        this.events = events;
        this.incidents = incidents;
        this.actions = actions;
        this.settings = settings;
        this.props = props;
        this.policies = policies;
        this.securityLab = securityLab;
        this.performance = performance;
    }

    public Dtos.DashboardSummary summary() {
        Long tid = TenantContext.requireTenantId();
        long totalEvents = events.countAll(tid);
        long totalIncidents = incidents.countAll(tid);
        long activeIncidents = incidents.countActive(tid);
        long criticalIncidents = incidents.countBySeverityAndOpen(tid, "CRITICAL");
        long totalActions = actions.countAll(tid);
        long pendingActions = actions.countPendingApproval(tid);
        long failedActions = actions.countByState(tid, "FAILED");

        Map<String, Long> eventsByLevel = new HashMap<>();
        for (String lvl : List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")) {
            eventsByLevel.put(lvl, events.countByLevel(tid, lvl));
        }
        Map<String, Long> incidentsBySeverity = new HashMap<>();
        for (String sev : List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")) {
            incidentsBySeverity.put(sev, incidents.countBySeverityAndOpen(tid, sev));
        }
        Map<String, Long> actionsByState = new HashMap<>();
        for (String st : List.of("EXECUTED", "REQUESTED", "FAILED", "ROLLED_BACK", "SKIPPED")) {
            actionsByState.put(st, actions.countByState(tid, st));
        }

        BigDecimal avgRisk = incidents.averageRiskScore(tid);
        if (avgRisk == null) avgRisk = BigDecimal.ZERO;

        List<Dtos.RecentIncident> recent = incidents.recent(tid, 5).stream()
                .map(i -> new Dtos.RecentIncident(i.id(), i.title(), i.severity(), i.status(),
                        i.riskScore(), i.createdAt()))
                .toList();

        boolean killSwitch = settings.killSwitch();
        return new Dtos.DashboardSummary(totalEvents, totalIncidents, activeIncidents, criticalIncidents,
                totalActions, pendingActions, failedActions, avgRisk, recent,
                eventsByLevel, incidentsBySeverity, actionsByState, killSwitch);
    }

    public Dtos.SecurityOverview securityOverview() {
        Long tid = TenantContext.requireTenantId();
        Instant now = Instant.now();
        Instant dayAgo = now.minusSeconds(24 * 60 * 60L);
        Instant detectionWindow = now.minusSeconds(5 * 60L);
        Instant detectionRecentWindow = now.minusSeconds(30L);
        Instant weekAgo = now.minusSeconds(7 * 24 * 60 * 60L);
        ApiPerformanceTracker.Snapshot api = performance.snapshot();
        List<String> transactions = List.of("financial.transaction", "payment.qr", "payment.card", "aml.transfer");
        List<String> apiEvents = List.of("api.request", "auth.login");
        List<Dtos.MetricPoint> fpTrend = new java.util.ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int offset = 6; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            Instant from = date.atStartOfDay(ZoneOffset.UTC).toInstant();
            Instant to = from.plusSeconds(24 * 60 * 60L);
            fpTrend.add(new Dtos.MetricPoint(date.toString(), incidents.countFalsePositiveBetween(tid, from, to)));
        }
        return new Dtos.SecurityOverview(
                incidents.countActive(tid),
                events.countByLevel(tid, "CRITICAL"),
                events.countByLevel(tid, "HIGH"),
                events.countHighRiskByTypes(tid, transactions),
                incidents.countAttackChains(tid),
                events.countHighRiskByTypes(tid, List.of("blockchain.transfer")),
                events.countHighRiskByTypes(tid, apiEvents),
                events.countHighRiskByTypes(tid, List.of("ai.tool_call")),
                actions.countByState(tid, "EXECUTED"),
                policies.countEnabled(tid),
                actions.countPendingApproval(tid),
                actions.countByApprovalState(tid, "REJECTED"),
                actions.countByState(tid, "ROLLED_BACK"),
                actions.countByState(tid, "FAILED"),
                securityLab.countSince(tid, dayAgo),
                events.countPending(tid),
                incidents.countReviewedSince(tid, weekAgo),
                incidents.countFalsePositiveSince(tid, weekAgo),
                fpTrend,
                events.detectionLatencyP95Ms(tid, detectionRecentWindow), events.countProcessedSince(tid, detectionRecentWindow),
                events.detectionLatencyP95Ms(tid, detectionWindow), events.countProcessedSince(tid, detectionWindow),
                events.detectionLatencyP95Ms(tid, dayAgo), events.countProcessedSince(tid, dayAgo),
                api.p50Ms(), api.p95Ms(), api.requestsPerSecond(), api.rollingSampleCount(),
                api.serverErrorCount(), api.observedAvailabilityPercent(),
                5000, 300,
                "API: ตั้งแต่เริ่มโปรเซส; p50/p95 จากคำขอล่าสุดไม่เกิน 1,000 รายการ · ตรวจจับ: p95 หน้าต่าง 30 วินาที, 5 นาที และ 24 ชั่วโมง · false positive: ผลทบทวน 7 วัน"
        );
    }

    public Dtos.HealthStatus health() {
        Long tid = TenantContext.requireTenantId();
        return new Dtos.HealthStatus("UP", "1.0.0",
                TenantContext.current() == null ? null : TenantContext.current().tenantCode(),
                props.getEventSimulator().isEnabled(), settings.killSwitch(), Instant.now());
    }
}
