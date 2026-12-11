package com.banksentryx.service;

import com.banksentryx.dto.Dtos;
import com.banksentryx.security.TenantContext;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Analytics return observed database values only. Unmeasured model metrics are null with an explicit status. */
@Service
public class AnalyticsService {
    private final SecurityEventService events;
    private final IncidentService incidents;
    private final ResponseActionService actions;

    public AnalyticsService(SecurityEventService events, IncidentService incidents, ResponseActionService actions) {
        this.events = events;
        this.incidents = incidents;
        this.actions = actions;
    }

    public Dtos.AnalyticsResult detections() {
        Long tenantId = TenantContext.requireTenantId();
        Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
        long reviewed = incidents.countReviewedSince(tenantId, Instant.now().minus(7, ChronoUnit.DAYS));
        long falsePositive = incidents.countFalsePositiveSince(tenantId, Instant.now().minus(7, ChronoUnit.DAYS));
        long confirmed = incidents.countConfirmedThreatSince(tenantId, Instant.now().minus(7, ChronoUnit.DAYS));
        long labeled = falsePositive + confirmed;
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalEvents", events.countAll(tenantId));
        metrics.put("eventsLast24h", events.countSince(tenantId, since));
        metrics.put("criticalEvents", events.countByLevel(tenantId, "CRITICAL"));
        metrics.put("highEvents", events.countByLevel(tenantId, "HIGH"));
        metrics.put("reviewedIncidents7d", reviewed);
        metrics.put("falsePositiveIncidents7d", falsePositive);
        metrics.put("precision", labeled == 0 ? null : (double) confirmed / labeled);
        metrics.put("falsePositiveRate", reviewed == 0 ? null : (double) falsePositive / reviewed);
        metrics.put("recall", null);
        metrics.put("f1", null);
        metrics.put("recallStatus", "NEEDS_FALSE_NEGATIVE_LABELS");
        metrics.put("seriesStatus", "NOT_COLLECTED");
        return new Dtos.AnalyticsResult(metrics, new ArrayList<>());
    }

    public Dtos.AnalyticsResult response() {
        Long tenantId = TenantContext.requireTenantId();
        long executed = actions.countByState(tenantId, "EXECUTED");
        long failed = actions.countByState(tenantId, "FAILED");
        long evaluated = executed + failed;
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalActions", actions.countAll(tenantId));
        metrics.put("executed", executed);
        metrics.put("failed", failed);
        metrics.put("pendingApproval", actions.countPendingApproval(tenantId));
        metrics.put("rejected", actions.countByApprovalState(tenantId, "REJECTED"));
        metrics.put("rolledBack", actions.countByState(tenantId, "ROLLED_BACK"));
        metrics.put("actionSuccessRate", evaluated == 0 ? null : (double) executed / evaluated);
        metrics.put("meanTimeToRespondSec", null);
        metrics.put("unsafeActionRate", null);
        metrics.put("responseTimeStatus", "NOT_MEASURED");
        return new Dtos.AnalyticsResult(metrics, new ArrayList<>());
    }

    public Dtos.AnalyticsResult incidents() {
        Long tenantId = TenantContext.requireTenantId();
        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalIncidents", incidents.countAll(tenantId));
        metrics.put("activeIncidents", incidents.countActive(tenantId));
        metrics.put("criticalOpen", incidents.countBySeverityAndOpen(tenantId, "CRITICAL"));
        metrics.put("detectionLatencyP95Ms", events.detectionLatencyP95Ms(tenantId, weekAgo));
        metrics.put("reviewedIncidents7d", incidents.countReviewedSince(tenantId, weekAgo));
        metrics.put("falsePositiveIncidents7d", incidents.countFalsePositiveSince(tenantId, weekAgo));
        metrics.put("meanTimeToDetectSec", null);
        metrics.put("meanTimeStatus", "NOT_MEASURED_AS_MEAN");
        return new Dtos.AnalyticsResult(metrics, new ArrayList<>());
    }
}
