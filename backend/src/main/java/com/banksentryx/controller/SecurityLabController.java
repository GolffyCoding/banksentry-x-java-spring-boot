package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.SecurityLabService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/security-lab")
public class SecurityLabController {
    private final SecurityLabService service;

    public SecurityLabController(SecurityLabService service) { this.service = service; }

    @GetMapping("/scenarios")
    public List<Dtos.SecurityLabScenario> scenarios() { return service.scenarios(); }

    @GetMapping("/runs")
    public List<Dtos.SecurityLabRunDto> recent(@RequestParam(defaultValue = "20") int limit) {
        return service.recent(limit);
    }

    @PostMapping("/runs")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST')")
    public Dtos.SecurityLabRunDto simulate(@RequestBody Dtos.SecurityLabRunRequest request) {
        return service.simulate(request);
    }
}
