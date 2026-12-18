package com.pharma.appgateway.feature;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ControlTowerFeatureClient {

    private final RestClient restClient;
    private final String controlTowerUrl;
    private final long ttlMs;
    private final ConcurrentHashMap<String, Boolean> cachedFlags = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> lastFetchedAt = new AtomicReference<>(Instant.EPOCH);

    public ControlTowerFeatureClient(
            @Value("${app.gateway.control-tower-url:http://localhost:8085}") String controlTowerUrl,
            @Value("${app.gateway.feature-cache-ttl-ms:2000}") long ttlMs
    ) {
        this.restClient = RestClient.create();
        this.controlTowerUrl = controlTowerUrl;
        this.ttlMs = Math.max(500L, ttlMs);
        cachedFlags.put("app_gateway_rollout", true);
        cachedFlags.put("batch_recall_quarantine", true);
        cachedFlags.put("audit_shipment_filter", true);
    }

    public Map<String, Boolean> getActiveFlags() {
        refreshIfStale();
        return Map.copyOf(cachedFlags);
    }

    public boolean isEnabled(String key, boolean defaultValue) {
        refreshIfStale();
        return cachedFlags.getOrDefault(key, defaultValue);
    }

    @SuppressWarnings("unchecked")
    private synchronized void refreshIfStale() {
        Instant now = Instant.now();
        if (now.toEpochMilli() - lastFetchedAt.get().toEpochMilli() < ttlMs) {
            return;
        }
        lastFetchedAt.set(now);
        try {
            Map<?, ?> raw = restClient.get()
                    .uri(controlTowerUrl + "/gateway/features/active")
                    .retrieve()
                    .body(Map.class);
            if (raw != null && !raw.isEmpty()) {
                Map<String, Boolean> parsed = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : raw.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() instanceof Boolean boolVal) {
                        parsed.put(String.valueOf(entry.getKey()), boolVal);
                    }
                }
                if (!parsed.isEmpty()) {
                    cachedFlags.putAll(parsed);
                }
            }
        } catch (Exception ignored) {
            // Keep last known flags if Control Tower (:8085) is not reachable
        }
    }
}