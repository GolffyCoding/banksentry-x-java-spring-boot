package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "ai_sessions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class AISession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "agent_id")
    private Long agentId;

    @Column(nullable = false, length = 32)
    private String status = "ACTIVE";

    @Column(name = "messages_json", columnDefinition = "text")
    private String messagesJson;

    @Column(name = "token_used", nullable = false)
    private Integer tokenUsed = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
