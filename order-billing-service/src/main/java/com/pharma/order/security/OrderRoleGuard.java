package com.pharma.order.security;

import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class OrderRoleGuard {

    public static final String ROLE_HEADER = "X-User-Role";
    private static final Set<String> ALLOWED_ROLES = Set.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN");
    private static final Set<String> OPS_ADMIN_ROLES = Set.of("WAREHOUSE_OPS", "ADMIN");

    public String normalizeOrDefault(String roleHeader) {
        if (roleHeader == null || roleHeader.isBlank()) {
            return "PHARMACY_BUYER";
        }
        String normalized = roleHeader.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported X-User-Role: " + roleHeader);
        }
        return normalized;
    }

    public void requireOrderReadOrCreateRole(String roleHeader) {
        normalizeOrDefault(roleHeader);
    }

    public void requireOpsOrAdminRole(String roleHeader) {
        String role = normalizeOrDefault(roleHeader);
        if (!OPS_ADMIN_ROLES.contains(role)) {
            throw new SecurityException("Role " + role + " is not authorized for privileged order operations");
        }
    }
}