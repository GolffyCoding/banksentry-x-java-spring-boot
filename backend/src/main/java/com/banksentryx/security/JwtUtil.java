package com.banksentryx.security;

import com.banksentryx.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class JwtUtil {

    private static final String DEFAULT_SECRET =
            "change-this-jwt-secret-in-production-please-use-a-long-random-string";

    private final AppProperties props;
    private final Environment env;
    private final SecretKey key;

    public JwtUtil(AppProperties props, Environment env) {
        this.props = props;
        this.env = env;
        byte[] keyBytes = props.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
            this.key = Keys.hmacShaKeyFor(padded);
        } else {
            this.key = Keys.hmacShaKeyFor(keyBytes);
        }
    }

    /**
     * Fail-fast: refuse to start in a non-dev profile if the JWT secret is still the
     * shipped default. The h2 / dev / test profiles are exempt so the demo keeps working.
     */
    @PostConstruct
    void validateSecret() {
        boolean usingDefault = DEFAULT_SECRET.equals(props.getJwt().getSecret());
        boolean devProfile = env.matchesProfiles("h2", "dev", "test");
        if (usingDefault) {
            if (devProfile) {
                log.warn("JwtUtil: ใช้ default JWT secret ในโปรไฟล์ทดสอบ — ตั้ง JWT_SECRET ก่อนใช้งานจริง");
            } else {
                throw new IllegalStateException(
                        "JwtUtil: ปฏิเสธการเริ่มทำงาน — JWT secret เป็นค่า default ตั้งแต่ส่งมอบ กรุณาตั้งค่า app.jwt.secret "
                                + "(หรือ env JWT_SECRET) เป็น string สุ่มยาวอย่างน้อย 32 ไบต์ก่อนรันใน production");
            }
        }
        if (props.getJwt().getSecret().getBytes(StandardCharsets.UTF_8).length < 32) {
            log.warn("JwtUtil: JWT secret สั้นกว่า 32 ไบต์ — ควรใช้ secret ที่ยาวกว่านี้");
        }
    }

    public String generate(Long userId, String username, String role, Long tenantId, String tenantCode) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("uid", userId);
        claims.put("role", role);
        claims.put("tid", tenantId);
        claims.put("tcode", tenantCode);
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuer(props.getJwt().getIssuer())
                .issuedAt(new Date(now))
                .expiration(new Date(now + props.getJwt().getExpirationMs()))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isValid(String token) {
        try {
            parse(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
