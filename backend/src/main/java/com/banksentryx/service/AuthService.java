package com.banksentryx.service;

import com.banksentryx.config.AppProperties;
import com.banksentryx.domain.RevokedToken;
import com.banksentryx.domain.Tenant;
import com.banksentryx.domain.User;
import com.banksentryx.dto.Dtos;
import com.banksentryx.dto.Dtos.AuthResponse;
import com.banksentryx.dto.Dtos.LoginRequest;
import com.banksentryx.dto.Dtos.UserView;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.RevokedTokenRepository;
import com.banksentryx.repository.TenantRepository;
import com.banksentryx.repository.UserRepository;
import com.banksentryx.security.JwtAuthFilter;
import com.banksentryx.security.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Date;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository users;
    private final TenantRepository tenants;
    private final PasswordEncoder encoder;
    private final JwtUtil jwt;
    private final AppProperties props;
    private final AuditLogger audit;
    private final RevokedTokenRepository revokedTokens;

    public AuthService(UserRepository users, TenantRepository tenants, PasswordEncoder encoder,
                       JwtUtil jwt, AppProperties props, AuditLogger audit, RevokedTokenRepository revokedTokens) {
        this.users = users;
        this.tenants = tenants;
        this.encoder = encoder;
        this.jwt = jwt;
        this.props = props;
        this.audit = audit;
        this.revokedTokens = revokedTokens;
    }

    public AuthResponse login(LoginRequest req) {
        User u = users.findByUsername(req.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"));
        if (!Boolean.TRUE.equals(u.getActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "บัญชีถูกปิดใช้งาน");
        }
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            audit.log(u.getUsername(), "LOGIN_FAILED", "user", String.valueOf(u.getId()), Map.of("reason", "bad_password"));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง");
        }
        Tenant t = u.getTenantId() == null ? null : tenants.findById(u.getTenantId()).orElse(null);
        String tenantCode = t != null ? t.getCode() : props.getDefaultTenant();
        String token = jwt.generate(u.getId(), u.getUsername(), u.getRole(), u.getTenantId(), tenantCode);
        UserView view = new UserView(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole(),
                u.getTenantId(), tenantCode, t != null ? t.getName() : "Global", u.getEmail());
        audit.log(u.getUsername(), "LOGIN_SUCCESS", "user", String.valueOf(u.getId()), Map.of("role", u.getRole()));
        return new AuthResponse(token, "Bearer", props.getJwt().getExpirationMs(), view);
    }

    public UserView currentUser() {
        var auth = com.banksentryx.security.TenantContext.require();
        User u = users.findById(auth.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ผู้ใช้ไม่พบ"));
        Tenant t = u.getTenantId() == null ? null : tenants.findById(u.getTenantId()).orElse(null);
        return new UserView(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole(),
                u.getTenantId(), auth.tenantCode(), t != null ? t.getName() : "Global", u.getEmail());
    }

    @org.springframework.transaction.annotation.Transactional
    public UserView updateProfile(Dtos.ProfileUpdateRequest req) {
        var auth = com.banksentryx.security.TenantContext.require();
        User u = users.findById(auth.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ผู้ใช้ไม่พบ"));
        if (req.displayName() != null && !req.displayName().isBlank()) u.setDisplayName(req.displayName().trim());
        if (req.email() != null) u.setEmail(req.email().trim());
        u = users.save(u);
        audit.log(u.getUsername(), "PROFILE_UPDATE", "user", String.valueOf(u.getId()), Map.of());
        Tenant t = u.getTenantId() == null ? null : tenants.findById(u.getTenantId()).orElse(null);
        return new UserView(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole(),
                u.getTenantId(), auth.tenantCode(), t != null ? t.getName() : "Global", u.getEmail());
    }

    @org.springframework.transaction.annotation.Transactional
    public void changePassword(Dtos.ChangePasswordRequest req) {
        var auth = com.banksentryx.security.TenantContext.require();
        User u = users.findById(auth.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ผู้ใช้ไม่พบ"));
        if (req.currentPassword() == null || !encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัสผ่านปัจจุบันไม่ถูกต้อง");
        }
        if (req.newPassword() == null || req.newPassword().length() < 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัสผ่านใหม่ต้องมีอย่างน้อย 12 ตัวอักษร");
        }
        if (encoder.matches(req.newPassword(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัสผ่านใหม่ต้องไม่ซ้ำกับรหัสผ่านเดิม");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        users.save(u);
        audit.log(u.getUsername(), "PASSWORD_CHANGE", "user", String.valueOf(u.getId()), Map.of());
    }

    /**
     * Server-side logout (H-02): record the token's hash in the revocation table so the
     * JwtAuthFilter rejects it on subsequent requests, even before its natural expiry.
     * Idempotent — revoking the same token twice is a no-op.
     */
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        Claims claims = jwt.parse(rawToken);
        String username = claims.getSubject();
        Date exp = claims.getExpiration();
        Instant expiresAt = exp != null ? exp.toInstant() : Instant.now().plusSeconds(60);
        String tokenHash = JwtAuthFilter.sha256(rawToken);
        if (revokedTokens.findByTokenHash(tokenHash).isEmpty()) {
            revokedTokens.save(RevokedToken.builder()
                    .tokenHash(tokenHash)
                    .username(username)
                    .revokedAt(Instant.now())
                    .expiresAt(expiresAt)
                    .build());
        }
        audit.log(username, "LOGOUT", "user", String.valueOf(claims.get("uid", Long.class)), Map.of());
    }
}
