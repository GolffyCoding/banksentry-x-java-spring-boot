package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.SecurityEventService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final SecurityEventService svc;

    public EventController(SecurityEventService svc) { this.svc = svc; }

    @GetMapping
    public Dtos.PageResponse<Dtos.EventDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String riskLevel) {
        return svc.list(page, size, riskLevel);
    }

    @GetMapping("/{id}")
    public Dtos.EventDto get(@PathVariable Long id) { return svc.get(id); }

    /** Event ingestion restricted to admins / platform operators.
     *  In production this should be a service-account/connector identity, not a human user. */
    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.EventDto ingest(@RequestBody Dtos.EventIngestRequest req) {
        return svc.ingest(req);
    }
}
