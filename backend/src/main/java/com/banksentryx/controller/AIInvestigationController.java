package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.AIInvestigationService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
public class AIInvestigationController {

    private final AIInvestigationService svc;

    public AIInvestigationController(AIInvestigationService svc) { this.svc = svc; }

    @GetMapping("/sessions")
    public java.util.List<Dtos.AISessionDto> listSessions() { return svc.listSessions(); }

    @GetMapping("/incidents/{incidentId}/sessions")
    public java.util.List<Dtos.AISessionDto> listByIncident(@PathVariable Long incidentId) {
        return svc.listByIncident(incidentId);
    }

    @PostMapping("/investigations")
    public Dtos.AIAskResponse ask(@RequestBody Dtos.AIAskRequest req) { return svc.ask(req); }
}
