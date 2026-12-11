package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.EvidenceService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents/{incidentId}/evidence")
public class EvidenceController {

    private final EvidenceService svc;

    public EvidenceController(EvidenceService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.EvidenceDto> list(@PathVariable Long incidentId) {
        return svc.list(incidentId);
    }

    @PostMapping
    public Dtos.EvidenceDto create(@PathVariable Long incidentId, @RequestBody Dtos.EvidenceRequest req) {
        return svc.create(incidentId, req);
    }
}
