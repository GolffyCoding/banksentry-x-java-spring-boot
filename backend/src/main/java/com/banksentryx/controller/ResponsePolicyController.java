package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.ResponsePolicyService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/response-policies")
public class ResponsePolicyController {

    private final ResponsePolicyService svc;

    public ResponsePolicyController(ResponsePolicyService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.PolicyDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.PolicyDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.PolicyDto create(@RequestBody Dtos.PolicyRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.PolicyDto update(@PathVariable Long id, @RequestBody Dtos.PolicyRequest req) { return svc.update(id, req); }

    @PostMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.PolicyDto toggle(@PathVariable Long id, @RequestBody Dtos.ToggleRequest req) {
        return svc.toggle(id, req.enabled());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
