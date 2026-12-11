package com.banksentryx.repository;

import com.banksentryx.domain.AIAgent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AIAgentRepository extends JpaRepository<AIAgent, Long> {
    List<AIAgent> findByTenantIdOrTenantIdIsNull(Long tenantId);
    List<AIAgent> findByEnabledTrue();
}
