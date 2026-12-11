package com.banksentryx.repository;

import com.banksentryx.domain.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    Page<AuditEvent> findAllByOrderByTimestampDesc(Pageable pageable);
    Page<AuditEvent> findByTenantIdOrderByTimestampDesc(Long tenantId, Pageable pageable);
    List<AuditEvent> findByTenantIdOrderByTimestampDesc(Long tenantId);

    /** Most recently inserted event (for hash-chain anchoring). */
    AuditEvent findFirstByOrderByIdDesc();
}
