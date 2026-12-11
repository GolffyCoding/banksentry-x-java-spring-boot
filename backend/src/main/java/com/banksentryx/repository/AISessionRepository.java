package com.banksentryx.repository;

import com.banksentryx.domain.AISession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AISessionRepository extends JpaRepository<AISession, Long> {
    List<AISession> findByTenantIdOrderByCreatedAtDesc(Long tenantId);
    List<AISession> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);
}
