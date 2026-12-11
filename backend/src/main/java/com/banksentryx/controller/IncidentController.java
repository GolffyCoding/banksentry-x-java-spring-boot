package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.IncidentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentService svc;

    public IncidentController(IncidentService svc) { this.svc = svc; }

    @GetMapping
    public Dtos.PageResponse<Dtos.IncidentDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        return svc.list(page, size, status);
    }

    @GetMapping("/{id}")
    public Dtos.IncidentDto get(@PathVariable Long id) { return svc.get(id); }

    @GetMapping("/{id}/timeline")
    public java.util.List<Dtos.IncidentTimelineEvent> timeline(@PathVariable Long id) { return svc.timeline(id); }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','FRAUD_ANALYST','AML_INVESTIGATOR')")
    public Dtos.IncidentDto update(@PathVariable Long id, @RequestBody Dtos.IncidentUpdateRequest req) {
        return svc.update(id, req);
    }
}
