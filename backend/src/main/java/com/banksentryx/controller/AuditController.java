package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.AuditService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/audit-events")
public class AuditController {

    private final AuditService svc;

    public AuditController(AuditService svc) { this.svc = svc; }

    @GetMapping
    public Dtos.PageResponse<Dtos.AuditDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return svc.list(page, size);
    }
}
