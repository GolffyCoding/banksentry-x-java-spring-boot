package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "ai_agents")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class AIAgent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(nullable = false, length = 128)
    private String role;

    private String purpose;

    @Column(name = "tool_allowlist_json", columnDefinition = "text")
    private String toolAllowlistJson;

    @Column(name = "token_budget", nullable = false)
    private Integer tokenBudget = 4096;

    @Column(name = "timeout_sec", nullable = false)
    private Integer timeoutSec = 30;

    @Column(name = "max_steps", nullable = false)
    private Integer maxSteps = 8;

    @Column(name = "model_version", length = 64)
    private String modelVersion;

    @Column(name = "prompt_version", length = 64)
    private String promptVersion;

    @Column(nullable = false)
    private Boolean enabled = true;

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
