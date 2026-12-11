package com.banksentryx.repository;

import com.banksentryx.domain.ThreatIntel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ThreatIntelRepository extends JpaRepository<ThreatIntel, Long> {
    List<ThreatIntel> findByTenantIdOrTenantIdIsNull(Long tenantId);
    Optional<ThreatIntel> findByIndicatorTypeAndIndicatorValue(String type, String value);
    List<ThreatIntel> findByIndicatorTypeAndIndicatorValueIn(String type, List<String> values);
}
