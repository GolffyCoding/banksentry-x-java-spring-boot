package com.banksentryx.service;

import com.banksentryx.domain.AuditEvent;
import com.banksentryx.dto.Dtos;
import com.banksentryx.repository.AuditEventRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class AuditService {

    private final AuditEventRepository repo;

    public AuditService(AuditEventRepository repo) {
        this.repo = repo;
    }

    public Dtos.PageResponse<Dtos.AuditDto> list(int page, int size) {
        var auth = TenantContext.require();
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp"));
        Page<AuditEvent> p = auth.isSuperAdmin()
                ? repo.findAllByOrderByTimestampDesc(pr)
                : repo.findByTenantIdOrderByTimestampDesc(auth.tenantId(), pr);
        List<Dtos.AuditDto> items = p.getContent().stream().map(this::toDto).toList();
        return new Dtos.PageResponse<>(items, new Dtos.PageMeta(p.getTotalElements(), page, size, p.getTotalPages()));
    }

    @SuppressWarnings("unchecked")
    public Dtos.AuditDto toDto(AuditEvent e) {
        Map<String, Object> details = e.getDetailsJson() == null ? Map.of() :
                JsonUtil.fromJson(e.getDetailsJson(), Map.class);
        if (details == null) details = Map.of();
        return new Dtos.AuditDto(e.getId(), e.getTenantId(), e.getActor(), e.getAction(),
                e.getResourceType(), e.getResourceId(), details, e.getTimestamp(), e.getHash(), e.getPrevHash());
    }
}
