package com.banksentryx.repository;

import com.banksentryx.domain.ResponseAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ResponseActionRepository extends JpaRepository<ResponseAction, Long> {
    Page<ResponseAction> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);
    List<ResponseAction> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);
    List<ResponseAction> findByTenantIdAndExecutionState(Long tenantId, String executionState);
    long countByTenantId(Long tenantId);
    long countByTenantIdAndExecutionState(Long tenantId, String executionState);
    long countByTenantIdAndApprovalState(Long tenantId, String approvalState);
}
