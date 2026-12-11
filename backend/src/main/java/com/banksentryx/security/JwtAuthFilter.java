package com.banksentryx.security;

import com.banksentryx.repository.RevokedTokenRepository;
import com.banksentryx.domain.RevokedToken;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ATTR_AUTH_USER = "authUser";
    public static final String ATTR_TENANT_ID = "tenantId";
    public static final String ATTR_TENANT_CODE = "tenantCode";

    private final JwtUtil jwtUtil;
    private final RevokedTokenRepository revokedTokens;

    public JwtAuthFilter(JwtUtil jwtUtil, RevokedTokenRepository revokedTokens) {
        this.jwtUtil = jwtUtil;
        this.revokedTokens = revokedTokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (jwtUtil.isValid(token)) {
                // Server-side revocation check (H-02): reject logged-out tokens even if not yet expired.
                String tokenHash = sha256(token);
                Optional<RevokedToken> revoked = revokedTokens.findByTokenHash(tokenHash);
                if (revoked.isEmpty()) {
                    Claims claims = jwtUtil.parse(token);
                    Long userId = claims.get("uid", Long.class);
                    String username = claims.getSubject();
                    String role = claims.get("role", String.class);
                    Long tenantId = claims.get("tid", Long.class);
                    String tenantCode = claims.get("tcode", String.class);
                    AuthUser user = new AuthUser(userId, username, role, tenantId, tenantCode, List.of());
                    request.setAttribute(ATTR_AUTH_USER, user);
                    request.setAttribute(ATTR_TENANT_ID, tenantId);
                    request.setAttribute(ATTR_TENANT_CODE, tenantCode);
                    var auth = new UsernamePasswordAuthenticationToken(user, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
                // If revoked: leave SecurityContext empty → downstream auth will reject with 403.
            }
        }
        chain.doFilter(request, response);
    }

    /** SHA-256 hash of the raw token string — used as the revocation lookup key. */
    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return "sha256:" + sb;
        } catch (Exception e) {
            return "err:" + e.getMessage();
        }
    }
}
