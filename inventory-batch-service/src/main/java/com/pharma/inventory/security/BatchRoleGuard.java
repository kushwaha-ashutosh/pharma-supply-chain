package com.pharma.inventory.security;

import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class BatchRoleGuard {

    public static final String ROLE_HEADER = "X-User-Role";
    private static final Set<String> VALID_ROLES = Set.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN");
    private static final Set<String> WAREHOUSE_ROLES = Set.of("WAREHOUSE_OPS", "ADMIN");

    public String requireValidRole(String roleHeader) {
        if (roleHeader == null || roleHeader.isBlank()) {
            return "PHARMACY_BUYER";
        }
        String role = roleHeader.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role)) {
            throw new IllegalArgumentException("Unsupported role: " + roleHeader);
        }
        return role;
    }

    public void requireWarehouseRole(String roleHeader) {
        String role = requireValidRole(roleHeader);
        if (!WAREHOUSE_ROLES.contains(role)) {
            throw new SecurityException("Role " + role + " is not authorized to mutate inventory batches");
        }
    }
}