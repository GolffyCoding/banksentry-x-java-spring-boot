package com.banksentryx.repository;

import com.banksentryx.domain.SecurityEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Collection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SecurityEventRepository extends JpaRepository<SecurityEvent, Long> {
    Page<SecurityEvent> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);
    List<SecurityEvent> findByTenantIdAndProcessedFalse(Long tenantId);
    List<SecurityEvent> findByTenantIdAndRiskLevelInOrderByCreatedAtDesc(Long tenantId, List<String> levels);
    List<SecurityEvent> findByTenantIdAndCreatedAtAfterOrderByCreatedAtDesc(Long tenantId, Instant after);
    List<SecurityEvent> findByTenantIdAndEventTypeInOrderByEventTimeDesc(Long tenantId, Collection<String> eventTypes);
    long countByTenantId(Long tenantId);
    long countByTenantIdAndRiskLevel(Long tenantId, String riskLevel);
    long countByTenantIdAndCreatedAtAfter(Long tenantId, Instant after);
    long countByTenantIdAndEventTypeIn(Long tenantId, Collection<String> eventTypes);
    long countByTenantIdAndEventTypeInAndRiskLevelIn(Long tenantId, Collection<String> eventTypes, Collection<String> levels);
    long countByTenantIdAndProcessedFalse(Long tenantId);
    long countByTenantIdAndProcessedTrueAndProcessedAtGreaterThanEqual(Long tenantId, Instant since);

    @Query(value = "select coalesce(percentile_cont(0.95) within group (order by extract(epoch from (processed_at - ingestion_time)) * 1000), 0) " +
            "from security_events where tenant_id = :tenantId and processed = true and processed_at >= :since", nativeQuery = true)
    Double detectionLatencyP95Ms(@Param("tenantId") Long tenantId, @Param("since") Instant since);
}
