package com.banksentryx.repository;

import com.banksentryx.domain.IncidentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface IncidentEventRepository extends JpaRepository<IncidentEvent, Long> {
    List<IncidentEvent> findByIncidentId(Long incidentId);
    List<IncidentEvent> findByIncidentIdOrderByAddedAtAsc(Long incidentId);
}
