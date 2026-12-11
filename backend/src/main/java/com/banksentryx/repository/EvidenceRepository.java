package com.banksentryx.repository;

import com.banksentryx.domain.EvidenceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EvidenceRepository extends JpaRepository<EvidenceRecord, Long> {
    List<EvidenceRecord> findByIncidentId(Long incidentId);
}
