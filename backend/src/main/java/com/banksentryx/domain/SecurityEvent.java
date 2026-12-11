package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "security_events")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class SecurityEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "source_system", length = 128)
    private String sourceSystem;

    @Column(name = "connector_id")
    private Long connectorId;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    @Column(name = "ingestion_time", nullable = false)
    private Instant ingestionTime;

    @Column(name = "entities_json", columnDefinition = "text")
    private String entitiesJson;

    @Column(name = "attributes_json", columnDefinition = "text")
    private String attributesJson;

    @Column(name = "risk_score", precision = 5, scale = 2)
    private BigDecimal riskScore;

    @Column(name = "risk_level", length = 16)
    private String riskLevel;

    @Column(name = "risk_confidence", precision = 5, scale = 2)
    private BigDecimal riskConfidence;

    @Column(name = "risk_evidence_json", columnDefinition = "text")
    private String riskEvidenceJson;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(nullable = false)
    private Boolean processed = false;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "schema_version", nullable = false, length = 16)
    private String schemaVersion = "1.0";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (ingestionTime == null) ingestionTime = Instant.now();
    }
}
