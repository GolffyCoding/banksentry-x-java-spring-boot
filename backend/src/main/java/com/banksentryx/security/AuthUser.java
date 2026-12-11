package com.banksentryx.security;

import java.util.List;

public record AuthUser(
        Long userId,
        String username,
        String role,
        Long tenantId,
        String tenantCode,
        List<String> permissions
) {
    public boolean isSuperAdmin() {
        return "SUPER_ADMIN".equals(role);
    }

    public boolean hasPermission(String perm) {
        return isSuperAdmin() || permissions.contains(perm);
    }
}
