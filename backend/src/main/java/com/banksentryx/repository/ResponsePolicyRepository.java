package com.banksentryx.repository;

import com.banksentryx.domain.ResponsePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ResponsePolicyRepository extends JpaRepository<ResponsePolicy, Long> {
    List<ResponsePolicy> findByTenantId(Long tenantId);
    List<ResponsePolicy> findByTenantIdAndEnabledTrue(Long tenantId);
    List<ResponsePolicy> findByTenantIdAndLevelAndEnabledTrue(Long tenantId, String level);
    long countByTenantIdAndEnabledTrue(Long tenantId);
}
