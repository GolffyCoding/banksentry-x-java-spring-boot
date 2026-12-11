package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.SystemSettingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/settings")
public class SystemSettingController {

    private final SystemSettingService svc;

    public SystemSettingController(SystemSettingService svc) { this.svc = svc; }

    @GetMapping
    public java.util.List<Dtos.SettingDto> list(@RequestParam(required = false) String category) {
        return svc.list(category);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.SettingDto upsert(@RequestBody Dtos.SettingRequest req) { return svc.upsert(req); }

    @PostMapping("/bulk")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public java.util.List<Dtos.SettingDto> bulk(@RequestBody Dtos.SettingsUpdateRequest req) {
        return svc.bulkUpsert(req);
    }
}
