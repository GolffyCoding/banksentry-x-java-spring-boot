package com.banksentryx.repository;

import com.banksentryx.domain.SecurityLabRun;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface SecurityLabRepository extends JpaRepository<SecurityLabRun, Long> {
    List<SecurityLabRun> findByTenantIdOrderByRunAtDesc(Long tenantId, Pageable pageable);
    long countByTenantIdAndRunAtAfter(Long tenantId, Instant since);
}
