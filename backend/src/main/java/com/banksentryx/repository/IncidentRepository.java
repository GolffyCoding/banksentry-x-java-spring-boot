package com.banksentryx.repository;

import com.banksentryx.domain.Incident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    Page<Incident> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);
    List<Incident> findByTenantIdAndStatusIn(Long tenantId, List<String> statuses);
    long countByTenantId(Long tenantId);
    long countByTenantIdAndStatus(Long tenantId, String status);
    long countByTenantIdAndStatusIn(Long tenantId, List<String> statuses);
    long countByTenantIdAndSeverityAndStatusIn(Long tenantId, String severity, List<String> statuses);
    long countByTenantIdAndCreatedAtAfter(Long tenantId, Instant after);
    long countByTenantIdAndVerdictAndCreatedAtAfter(Long tenantId, String verdict, Instant after);
    long countByTenantIdAndCreatedAtAfterAndVerdictNot(Long tenantId, Instant after, String verdict);
    long countByTenantIdAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(Long tenantId, Instant from, Instant to);
    long countByTenantIdAndVerdictAndVerdictReviewedAtGreaterThanEqualAndVerdictReviewedAtLessThan(Long tenantId, String verdict, Instant from, Instant to);

    @Query(value = "select count(*) from (select i.id from incidents i join incident_events ie on ie.incident_id = i.id " +
            "where i.tenant_id = :tenantId group by i.id having count(ie.event_id) > 1) correlated", nativeQuery = true)
    long countAttackChains(@Param("tenantId") Long tenantId);

    @Query("select avg(i.riskScore) from Incident i where i.tenantId = :tenantId and i.riskScore is not null")
    java.math.BigDecimal averageRiskScore(@Param("tenantId") Long tenantId);
}
