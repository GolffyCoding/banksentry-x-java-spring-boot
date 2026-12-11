package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "threat_intel")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class ThreatIntel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "indicator_type", nullable = false, length = 32)
    private String indicatorType;

    @Column(name = "indicator_value", nullable = false, length = 255)
    private String indicatorValue;

    @Column(nullable = false, length = 32)
    private String reputation = "SUSPICIOUS";

    @Column(length = 128)
    private String source;

    @Column(name = "confidence", precision = 5, scale = 2)
    private BigDecimal confidence = new BigDecimal("0.50");

    @Column(name = "first_seen", nullable = false)
    private Instant firstSeen;

    @Column(name = "last_seen", nullable = false)
    private Instant lastSeen;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(length = 128)
    private String license;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (firstSeen == null) firstSeen = now;
        if (lastSeen == null) lastSeen = now;
    }
}
