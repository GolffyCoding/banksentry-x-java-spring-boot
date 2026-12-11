package com.banksentryx.repository;

import com.banksentryx.domain.DetectionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DetectionRuleRepository extends JpaRepository<DetectionRule, Long> {
    List<DetectionRule> findByTenantId(Long tenantId);
    List<DetectionRule> findByTenantIdAndEventType(Long tenantId, String eventType);
    List<DetectionRule> findByTenantIdAndEnabledTrueOrderByPriorityAsc(Long tenantId);
}
