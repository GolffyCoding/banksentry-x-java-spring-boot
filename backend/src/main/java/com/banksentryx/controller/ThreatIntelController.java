package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.ThreatIntelService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/threat-intel")
public class ThreatIntelController {

    private final ThreatIntelService svc;

    public ThreatIntelController(ThreatIntelService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.ThreatIntelDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.ThreatIntelDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.ThreatIntelDto create(@RequestBody Dtos.ThreatIntelRequest req) { return svc.create(req); }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
