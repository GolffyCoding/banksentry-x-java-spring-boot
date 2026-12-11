package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.ResponseActionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ResponseActionController {

    private final ResponseActionService svc;

    public ResponseActionController(ResponseActionService svc) { this.svc = svc; }

    @GetMapping("/response-actions")
    public Dtos.PageResponse<Dtos.ActionDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return svc.list(page, size);
    }

    @GetMapping("/incidents/{incidentId}/actions")
    public java.util.List<Dtos.ActionDto> listByIncident(@PathVariable Long incidentId) {
        return svc.listByIncident(incidentId);
    }

    @GetMapping("/response-actions/{id}")
    public Dtos.ActionDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping("/response-actions")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN')")
    public Dtos.ActionDto request(@RequestBody Dtos.ActionRequest req) { return svc.request(req); }

    /** L4 approval — restricted to TENANT_ADMIN / COMPLIANCE_AUDITOR / SUPER_ADMIN.
     *  SOC_ANALYST cannot approve critical financial/destructive actions. */
    @PostMapping("/response-actions/{id}/approve")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','COMPLIANCE_AUDITOR','SUPER_ADMIN')")
    public Dtos.ActionDto approve(@PathVariable Long id, @RequestBody Dtos.ApprovalRequest req) {
        return svc.approve(id, req);
    }

    @PostMapping("/response-actions/{id}/verify")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','SUPER_ADMIN')")
    public Dtos.ActionDto verify(@PathVariable Long id) { return svc.verify(id); }

    @PostMapping("/response-actions/{id}/rollback")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.ActionDto rollback(@PathVariable Long id) { return svc.rollback(id); }
}
