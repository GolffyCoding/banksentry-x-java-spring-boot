package com.banksentryx.repository;

import com.banksentryx.domain.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {

    Optional<RevokedToken> findByTokenHash(String tokenHash);

    /** Remove rows whose underlying token has already expired (housekeeping). */
    long deleteByExpiresAtBefore(Instant cutoff);
}
