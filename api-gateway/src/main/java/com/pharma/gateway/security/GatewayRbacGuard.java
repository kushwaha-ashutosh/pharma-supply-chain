package com.pharma.gateway.security;

import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

@Component
public class GatewayRbacGuard {

    public static final String ROLE_HEADER = "X-User-Role";
    public static final String DEFAULT_ROLE = "PHARMACY_BUYER";
    private static final Set<String> VALID_ROLES = Set.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN");

    public String normalizeRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return DEFAULT_ROLE;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported role: " + rawRole);
        }
        return normalized;
    }

    public boolean isAllowed(String role, HttpMethod method, String path) {
        if ("ADMIN".equals(role)) {
            return true;
        }
        boolean isWrite = method == HttpMethod.POST
                || method == HttpMethod.PUT
                || method == HttpMethod.PATCH
                || method == HttpMethod.DELETE;

        if (isWrite && (path.startsWith("/api/batches") || path.startsWith("/api/inventory"))) {
            return "WAREHOUSE_OPS".equals(role);
        }
        return true;
    }
}