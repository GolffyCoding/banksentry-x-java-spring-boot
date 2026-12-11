package com.banksentryx.service;

import com.banksentryx.domain.Tenant;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.TenantRepository;
import com.banksentryx.security.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TenantService {

    private final TenantRepository repo;
    private final AuditLogger audit;

    public TenantService(TenantRepository repo, AuditLogger audit) {
        this.repo = repo;
        this.audit = audit;
    }

    public List<Dtos.TenantView> list() {
        return repo.findAll().stream().map(this::toView).toList();
    }

    public Dtos.TenantView get(Long id) {
        return toView(repo.findById(id).orElseThrow(() -> new IllegalArgumentException("ไม่พบ tenant: " + id)));
    }

    @Transactional
    public Dtos.TenantView create(Dtos.TenantRequest req) {
        if (req.code() == null || req.code().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tenant code ต้องไม่ว่าง");
        }
        if (repo.findByCode(req.code()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "tenant code ซ้ำ: " + req.code());
        }
        Tenant t = Tenant.builder()
                .code(req.code())
                .name(req.name())
                .description(req.description())
                .active(req.active() == null ? true : req.active())
                .build();
        t = repo.save(t);
        audit.log(TenantContext.actorName(), "TENANT_CREATE", "tenant", String.valueOf(t.getId()),
                java.util.Map.of("code", t.getCode(), "name", t.getName()));
        return toView(t);
    }

    @Transactional
    public Dtos.TenantView update(Long id, Dtos.TenantRequest req) {
        Tenant t = repo.findById(id).orElseThrow(() -> new IllegalArgumentException("ไม่พบ tenant: " + id));
        if (req.name() != null) t.setName(req.name());
        if (req.description() != null) t.setDescription(req.description());
        if (req.active() != null) t.setActive(req.active());
        t = repo.save(t);
        audit.log(TenantContext.actorName(), "TENANT_UPDATE", "tenant", String.valueOf(t.getId()), java.util.Map.of("name", t.getName()));
        return toView(t);
    }

    @Transactional
    public void delete(Long id) {
        repo.deleteById(id);
        audit.log(TenantContext.actorName(), "TENANT_DELETE", "tenant", String.valueOf(id), java.util.Map.of());
    }

    public Dtos.TenantView toView(Tenant t) {
        return new Dtos.TenantView(t.getId(), t.getCode(), t.getName(), t.getDescription(), t.getActive(), t.getCreatedAt());
    }
}
