package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final DashboardService dashboard;

    public HealthController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/health")
    public Dtos.HealthStatus health() {
        // Public endpoint — return a fixed OK without auth context
        return new Dtos.HealthStatus("UP", "1.0.0", null, true, false, java.time.Instant.now());
    }

    @GetMapping("/dashboard/summary")
    public Dtos.DashboardSummary summary() {
        return dashboard.summary();
    }

    @GetMapping("/dashboard/security-overview")
    public Dtos.SecurityOverview securityOverview() { return dashboard.securityOverview(); }
}
