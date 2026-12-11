package com.banksentryx.security;

import com.banksentryx.config.SecurityConfig;

/**
 * Static helpers to obtain the authenticated user and tenant from the current request.
 */
public final class TenantContext {

    private TenantContext() {}

    public static AuthUser current() {
        return SecurityConfig.current();
    }

    public static AuthUser require() {
        AuthUser u = current();
        if (u == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required");
        }
        return u;
    }

    public static Long requireTenantId() {
        return require().tenantId();
    }

    public static String actorName() {
        AuthUser u = current();
        return u == null ? "system" : u.username();
    }
}
