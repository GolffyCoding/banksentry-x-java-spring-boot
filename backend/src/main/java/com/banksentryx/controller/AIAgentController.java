package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.AIAgentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai-agents")
public class AIAgentController {

    private final AIAgentService svc;

    public AIAgentController(AIAgentService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.AgentDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    public Dtos.AgentDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.AgentDto create(@RequestBody Dtos.AgentRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.AgentDto update(@PathVariable Long id, @RequestBody Dtos.AgentRequest req) { return svc.update(id, req); }

    @PostMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.AgentDto toggle(@PathVariable Long id, @RequestBody Dtos.ToggleRequest req) {
        return svc.toggle(id, req.enabled());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
