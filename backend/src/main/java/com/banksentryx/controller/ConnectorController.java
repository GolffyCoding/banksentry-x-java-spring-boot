package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.ConnectorService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/connectors")
public class ConnectorController {

    private final ConnectorService svc;

    public ConnectorController(ConnectorService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.ConnectorDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.ConnectorDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.ConnectorDto create(@RequestBody Dtos.ConnectorRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.ConnectorDto update(@PathVariable Long id, @RequestBody Dtos.ConnectorRequest req) { return svc.update(id, req); }

    @PostMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.ConnectorDto toggle(@PathVariable Long id, @RequestBody Dtos.ToggleRequest req) {
        return svc.toggle(id, req.enabled());
    }

    @PostMapping("/{id}/test")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN','SOC_ANALYST')")
    public Dtos.ConnectorTestResult test(@PathVariable Long id) { return svc.test(id); }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
