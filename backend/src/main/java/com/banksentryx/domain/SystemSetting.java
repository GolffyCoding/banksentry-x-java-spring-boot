package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "system_settings",
       uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "category", "setting_key"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class SystemSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(nullable = false, length = 64)
    private String category;

    // "key"/"value" are SQL reserved words in H2 (and non-portable); map to safe column names.
    @Column(name = "setting_key", nullable = false, length = 128)
    private String key;

    @Column(name = "setting_value", columnDefinition = "text")
    private String value;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
