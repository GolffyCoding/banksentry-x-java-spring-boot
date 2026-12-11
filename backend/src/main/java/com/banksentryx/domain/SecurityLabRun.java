package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Simulated attack telemetry. Kept out of security_events and the production RuleEngine. */
@Entity
@Table(name = "attack_runs", schema = "security_lab")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SecurityLabRun {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "scenario_code", nullable = false, length = 64)
    private String scenarioCode;

    @Column(name = "attack_family", nullable = false, length = 128)
    private String attackFamily;

    @Column(nullable = false, length = 16)
    private String severity;

    @Column(name = "attacker_view", nullable = false)
    private String attackerView;

    @Column(name = "defense_outcome", nullable = false)
    private String defenseOutcome;

    @Column(precision = 5, scale = 2)
    private BigDecimal confidence;

    @Column(name = "evidence_json", nullable = false, columnDefinition = "text")
    private String evidenceJson;

    @Column(name = "run_at", nullable = false)
    private Instant runAt;

    @PrePersist
    void prePersist() { if (runAt == null) runAt = Instant.now(); }
}
