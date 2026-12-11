package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "audit_events")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(nullable = false, length = 128)
    private String actor;

    @Column(nullable = false, length = 128)
    private String action;

    @Column(name = "resource_type", length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 128)
    private String resourceId;

    @Column(name = "details_json", columnDefinition = "text")
    private String detailsJson;

    @Column(nullable = false, updatable = false)
    private Instant timestamp;

    /** Hash of the immediately preceding audit event — forms a tamper-evident chain. */
    @Column(name = "prev_hash", length = 128)
    private String prevHash;

    @Column(length = 128)
    private String hash;

    @PrePersist
    void prePersist() {
        if (timestamp == null) timestamp = Instant.now();
    }
}
