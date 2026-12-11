package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.DetectionRuleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/detection-rules")
public class DetectionRuleController {

    private final DetectionRuleService svc;

    public DetectionRuleController(DetectionRuleService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.RuleDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.RuleDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN')")
    public Dtos.RuleDto create(@RequestBody Dtos.RuleRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN')")
    public Dtos.RuleDto update(@PathVariable Long id, @RequestBody Dtos.RuleRequest req) { return svc.update(id, req); }

    @PostMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN')")
    public Dtos.RuleDto toggle(@PathVariable Long id, @RequestBody Dtos.ToggleRequest req) {
        return svc.toggle(id, req.enabled());
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN','FRAUD_ANALYST')")
    public Map<String, Object> simulate(@PathVariable Long id, @RequestBody Map<String, Object> fakeAttributes) {
        return svc.simulate(id, fakeAttributes);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
