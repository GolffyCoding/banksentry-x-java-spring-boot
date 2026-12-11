package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "response_policies")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class ResponsePolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 255)
    private String name;

    private String description;

    @Column(nullable = false, length = 8)
    private String level;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "conditions_json", columnDefinition = "text")
    private String conditionsJson;

    @Column(name = "auto_execute", nullable = false)
    private Boolean autoExecute = false;

    @Column(name = "requires_approval", nullable = false)
    private Boolean requiresApproval = false;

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
