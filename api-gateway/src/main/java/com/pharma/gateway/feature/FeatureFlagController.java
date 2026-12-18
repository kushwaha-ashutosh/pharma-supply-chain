package com.pharma.gateway.feature;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/gateway/features")
public class FeatureFlagController {

    public record FeatureFlag(
            String key,
            String name,
            String description,
            boolean enabled,
            int rolloutPercentage,
            List<String> allowedRoles,
            Instant updatedAt,
            String updatedBy
    ) {}

    public record UpdateFeatureRequest(
            Boolean enabled,
            Integer rolloutPercentage,
            List<String> allowedRoles
    ) {}

    private final ConcurrentHashMap<String, FeatureFlag> flags = new ConcurrentHashMap<>();

    public FeatureFlagController() {
        Instant now = Instant.now();
        seed(new FeatureFlag(
                "inline_contract_pricing",
                "Inline Contract Pricing",
                "Allow inline base/bulk contract price editing on formulary SKUs",
                true,
                100,
                List.of("ADMIN"),
                now,
                "SYSTEM"
        ));
        seed(new FeatureFlag(
                "audit_shipment_filter",
                "Audit & Shipment Live Filter",
                "Filter shipments and immutable audit logs by event, order, batch, or status",
                true,
                100,
                List.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN"),
                now,
                "SYSTEM"
        ));
        seed(new FeatureFlag(
                "batch_recall_quarantine",
                "Batch Recall & FEFO Quarantine",
                "Quarantine recalled batches and skip them during FEFO cold-chain reservation",
                true,
                100,
                List.of("WAREHOUSE_OPS", "ADMIN"),
                now,
                "SYSTEM"
        ));
        seed(new FeatureFlag(
                "app_gateway_rollout",
                "Operational App (:8086 / :8087) Rollout",
                "Enable role-scoped login and operational gateway routing for pharmacy and warehouse staff",
                true,
                100,
                List.of("PHARMACY_BUYER", "WAREHOUSE_OPS"),
                now,
                "SYSTEM"
        ));
    }

    private void seed(FeatureFlag flag) {
        flags.put(flag.key(), flag);
    }

    @GetMapping
    public Map<String, Object> listFlags() {
        return Map.of(
                "updatedAt", Instant.now().toString(),
                "features", flags.values().stream().sorted((a, b) -> a.key().compareTo(b.key())).toList()
        );
    }

    @GetMapping("/active")
    public Map<String, Boolean> activeMap() {
        Map<String, Boolean> active = new LinkedHashMap<>();
        flags.values().stream().sorted((a, b) -> a.key().compareTo(b.key()))
                .forEach(f -> active.put(f.key(), f.enabled() && f.rolloutPercentage() > 0));
        return active;
    }

    @PatchMapping("/{key}")
    public ResponseEntity<?> updateFlag(
            @PathVariable String key,
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role,
            @RequestBody UpdateFeatureRequest req
    ) {
        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Only ADMIN can modify feature flags from the Control Tower"));
        }
        FeatureFlag current = flags.get(key);
        if (current == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Unknown feature flag: " + key));
        }
        boolean nextEnabled = req.enabled() != null ? req.enabled() : current.enabled();
        int nextRollout = req.rolloutPercentage() != null
                ? Math.max(0, Math.min(100, req.rolloutPercentage()))
                : current.rolloutPercentage();
        List<String> nextRoles = req.allowedRoles() != null && !req.allowedRoles().isEmpty()
                ? req.allowedRoles()
                : current.allowedRoles();

        FeatureFlag updated = new FeatureFlag(
                current.key(),
                current.name(),
                current.description(),
                nextEnabled,
                nextRollout,
                nextRoles,
                Instant.now(),
                role.toUpperCase()
        );
        flags.put(key, updated);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/reset")
    public ResponseEntity<?> resetFlags(
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role
    ) {
        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Only ADMIN can reset feature flags"));
        }
        flags.clear();
        Instant now = Instant.now();
        seed(new FeatureFlag("inline_contract_pricing", "Inline Contract Pricing",
                "Allow inline base/bulk contract price editing on formulary SKUs", true, 100, List.of("ADMIN"), now, "ADMIN"));
        seed(new FeatureFlag("audit_shipment_filter", "Audit & Shipment Live Filter",
                "Filter shipments and immutable audit logs by event, order, batch, or status", true, 100, List.of("PHARMACY_BUYER", "WAREHOUSE_OPS", "ADMIN"), now, "ADMIN"));
        seed(new FeatureFlag("batch_recall_quarantine", "Batch Recall & FEFO Quarantine",
                "Quarantine recalled batches and skip them during FEFO cold-chain reservation", true, 100, List.of("WAREHOUSE_OPS", "ADMIN"), now, "ADMIN"));
        seed(new FeatureFlag("app_gateway_rollout", "Operational App (:8086 / :8087) Rollout",
                "Enable role-scoped login and operational gateway routing for pharmacy and warehouse staff", true, 100, List.of("PHARMACY_BUYER", "WAREHOUSE_OPS"), now, "ADMIN"));
        return ResponseEntity.ok(listFlags());
    }
}
