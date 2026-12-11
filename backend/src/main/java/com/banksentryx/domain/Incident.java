package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "incidents")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Incident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 32)
    private String severity = "MEDIUM";

    @Column(nullable = false, length = 32)
    private String status = "OPEN";

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String verdict = "UNREVIEWED";

    @Column(name = "verdict_reviewed_at")
    private Instant verdictReviewedAt;

    @Column(name = "risk_score", precision = 5, scale = 2)
    private BigDecimal riskScore;

    @Column(name = "confidence", precision = 5, scale = 2)
    private BigDecimal confidence = new BigDecimal("0.50");

    @Column(name = "affected_entities_json", columnDefinition = "text")
    private String affectedEntitiesJson;

    private String summary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (verdict == null) verdict = "UNREVIEWED";
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
