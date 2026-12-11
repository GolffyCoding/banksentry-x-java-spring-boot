package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "evidence_records")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class EvidenceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(nullable = false, length = 64)
    private String type;

    @Column(name = "content_json", columnDefinition = "text")
    private String contentJson;

    @Column(length = 255)
    private String source;

    @Column(name = "collected_at", nullable = false, updatable = false)
    private Instant collectedAt;

    @Column(length = 128)
    private String hash;

    @PrePersist
    void prePersist() {
        if (collectedAt == null) collectedAt = Instant.now();
    }
}
