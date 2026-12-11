package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService svc;

    public UserController(UserService svc) { this.svc = svc; }

    @GetMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public java.util.List<Dtos.UserDto> list() { return svc.list(); }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.UserDto get(@PathVariable Long id) { return svc.get(id); }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.UserDto create(@RequestBody Dtos.UserRequest req) { return svc.create(req); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public Dtos.UserDto update(@PathVariable Long id, @RequestBody Dtos.UserRequest req) { return svc.update(id, req); }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SUPER_ADMIN')")
    public void delete(@PathVariable Long id) { svc.delete(id); }
}
