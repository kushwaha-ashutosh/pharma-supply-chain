package com.pharma.shipment.security;

import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ShipmentRoleGuard {

    public static final String ROLE_HEADER = "X-User-Role";
    private static final Set<String> VALID_ROLES = Set.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN");
    private static final Set<String> OPS_ROLES = Set.of("WAREHOUSE_OPS", "ADMIN");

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

    public void requireOpsRole(String roleHeader) {
        String role = requireValidRole(roleHeader);
        if (!OPS_ROLES.contains(role)) {
            throw new SecurityException("Role " + role + " is not authorized to mutate shipments or audit records");
        }
    }
}