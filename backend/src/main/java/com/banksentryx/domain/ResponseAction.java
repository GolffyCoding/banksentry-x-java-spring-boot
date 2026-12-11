package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "response_actions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class ResponseAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(nullable = false, length = 8)
    private String level;

    @Column(name = "target_resource", length = 255)
    private String targetResource;

    @Column(name = "reason_codes_json", columnDefinition = "text")
    private String reasonCodesJson;

    @Column(name = "risk_level", length = 16)
    private String riskLevel;

    @Column(name = "approval_state", nullable = false, length = 32)
    private String approvalState = "AUTO";

    @Column(name = "execution_state", nullable = false, length = 32)
    private String executionState = "REQUESTED";

    @Column(name = "requested_by", length = 128)
    private String requestedBy;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "rollback_reference", length = 128)
    private String rollbackReference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
