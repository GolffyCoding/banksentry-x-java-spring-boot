package com.banksentryx.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

/**
 * Records revoked (logged-out) JWTs so a stateless token can be invalidated server-side.
 * Rows are pruned once the token's original expiry passes (the token would be invalid anyway).
 */
@Entity
@Table(name = "revoked_tokens",
       indexes = @Index(name = "idx_revoked_token_hash", columnList = "token_hash", unique = true))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class RevokedToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(nullable = false, length = 128)
    private String username;

    @Column(name = "revoked_at", nullable = false)
    private Instant revokedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
