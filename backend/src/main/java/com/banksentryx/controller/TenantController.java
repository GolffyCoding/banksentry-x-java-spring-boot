package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.TenantService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantController {

    private final TenantService svc;

    public TenantController(TenantService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.TenantView> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.TenantView get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Dtos.TenantView create(@RequestBody Dtos.TenantRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.TenantView update(@PathVariable Long id, @RequestBody Dtos.TenantRequest req) { return svc.update(id, req); }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
