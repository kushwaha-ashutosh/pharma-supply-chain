package com.pharma.gateway.registry;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
@RequestMapping("/api/registry")
public class OrgRegistryController {

    public static class PharmacyRecord {
        public String id;
        public String legalName;
        public String branchCode;
        public String licenseNumber;
        public String city;
        public String contactEmail;
        public String password;
        public String status;
        public String kycStatus;
        public double creditLimit;
        public double availableCredit;
    }

    public static class WarehouseRecord {
        public String id;
        public String hubName;
        public String warehouseCode;
        public String licenseNumber;
        public String city;
        public boolean coldChainSupported;
        public int capacityUnits;
        public String contactEmail;
        public String password;
        public String status;
    }

    public static class RegistryStore {
        public List<PharmacyRecord> pharmacies = new ArrayList<>();
        public List<WarehouseRecord> warehouses = new ArrayList<>();
    }

    public record StatusRequest(String status) {}

    private final ObjectMapper mapper;
    private final Path storePath;

    public OrgRegistryController() {
        this.mapper = new ObjectMapper();
        Path candidate = Paths.get("data", "org-registry.json");
        if (!Files.exists(candidate) && Files.exists(Paths.get("..", "data", "org-registry.json"))) {
            candidate = Paths.get("..", "data", "org-registry.json");
        }
        this.storePath = candidate;
    }

    private synchronized RegistryStore load() {
        try {
            if (!Files.exists(storePath)) {
                RegistryStore seed = new RegistryStore();
                PharmacyRecord p = new PharmacyRecord();
                p.id = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
                p.legalName = "Apex Care Pharmacy";
                p.branchCode = "BLR-01";
                p.licenseNumber = "KA-BLR-2026-001";
                p.city = "Bengaluru";
                p.contactEmail = "pharmacy.blr@medvault.local";
                p.password = "Pharmacy@123";
                p.status = "ACTIVE";
                p.kycStatus = "VERIFIED";
                p.creditLimit = 500000;
                p.availableCredit = 500000;
                seed.pharmacies.add(p);

                WarehouseRecord w = new WarehouseRecord();
                w.id = "WH-BLR-COLD-01";
                w.hubName = "Bengaluru Cold-Chain Hub";
                w.warehouseCode = "WH-BLR-COLD-01";
                w.licenseNumber = "KA-WH-2026-001";
                w.city = "Bengaluru";
                w.coldChainSupported = true;
                w.capacityUnits = 50000;
                w.contactEmail = "warehouse.ops@medvault.local";
                w.password = "Warehouse@123";
                w.status = "ACTIVE";
                seed.warehouses.add(w);
                save(seed);
                return seed;
            }
            return mapper.readValue(storePath.toFile(), RegistryStore.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to read org-registry.json", ex);
        }
    }

    private synchronized void save(RegistryStore store) {
        try {
            if (storePath.getParent() != null) {
                Files.createDirectories(storePath.getParent());
            }
            mapper.writeValue(storePath.toFile(), store);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to write org-registry.json", ex);
        }
    }

    private boolean isAdmin(String role) {
        return "ADMIN".equalsIgnoreCase(role);
    }

    @GetMapping("/pharmacies")
    public List<Map<String, Object>> listPharmacies() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (PharmacyRecord p : load().pharmacies) {
            out.add(sanitizePharmacy(p));
        }
        return out;
    }

    @PostMapping("/pharmacies")
    public ResponseEntity<?> addPharmacy(
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role,
            @RequestBody PharmacyRecord req
    ) {
        if (!isAdmin(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ADMIN role required"));
        }
        RegistryStore store = load();
        String email = req.contactEmail == null ? "" : req.contactEmail.trim().toLowerCase(Locale.ROOT);
        boolean dup = store.pharmacies.stream().anyMatch(p ->
                (p.contactEmail != null && p.contactEmail.equalsIgnoreCase(email))
                        || (req.branchCode != null && req.branchCode.equalsIgnoreCase(p.branchCode)));
        if (dup) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Pharmacy email or branchCode already exists"));
        }
        PharmacyRecord rec = new PharmacyRecord();
        rec.id = (req.id == null || req.id.isBlank()) ? UUID.randomUUID().toString() : req.id.trim();
        rec.legalName = req.legalName;
        rec.branchCode = req.branchCode;
        rec.licenseNumber = req.licenseNumber;
        rec.city = req.city;
        rec.contactEmail = email;
        rec.password = (req.password == null || req.password.isBlank()) ? "Pharmacy@123" : req.password;
        rec.status = (req.status == null || req.status.isBlank()) ? "ACTIVE" : req.status.toUpperCase(Locale.ROOT);
        rec.kycStatus = (req.kycStatus == null || req.kycStatus.isBlank()) ? "VERIFIED" : req.kycStatus.toUpperCase(Locale.ROOT);
        rec.creditLimit = req.creditLimit > 0 ? req.creditLimit : 250000;
        rec.availableCredit = req.availableCredit > 0 ? req.availableCredit : rec.creditLimit;
        store.pharmacies.add(rec);
        save(store);
        return ResponseEntity.status(HttpStatus.CREATED).body(sanitizePharmacy(rec));
    }

    @PatchMapping("/pharmacies/{id}/status")
    public ResponseEntity<?> setPharmacyStatus(
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role,
            @PathVariable String id,
            @RequestBody StatusRequest req
    ) {
        if (!isAdmin(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ADMIN role required"));
        }
        RegistryStore store = load();
        for (PharmacyRecord p : store.pharmacies) {
            if (p.id.equals(id)) {
                p.status = req.status().toUpperCase(Locale.ROOT);
                if ("ACTIVE".equals(p.status)) {
                    p.kycStatus = "VERIFIED";
                }
                save(store);
                return ResponseEntity.ok(sanitizePharmacy(p));
            }
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Pharmacy not found"));
    }

    @GetMapping("/warehouses")
    public List<Map<String, Object>> listWarehouses() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (WarehouseRecord w : load().warehouses) {
            out.add(sanitizeWarehouse(w));
        }
        return out;
    }

    @PostMapping("/warehouses")
    public ResponseEntity<?> addWarehouse(
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role,
            @RequestBody WarehouseRecord req
    ) {
        if (!isAdmin(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ADMIN role required"));
        }
        RegistryStore store = load();
        String email = req.contactEmail == null ? "" : req.contactEmail.trim().toLowerCase(Locale.ROOT);
        boolean dup = store.warehouses.stream().anyMatch(w ->
                (w.contactEmail != null && w.contactEmail.equalsIgnoreCase(email))
                        || (req.warehouseCode != null && req.warehouseCode.equalsIgnoreCase(w.warehouseCode)));
        if (dup) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Warehouse email or code already exists"));
        }
        WarehouseRecord rec = new WarehouseRecord();
        rec.id = (req.warehouseCode != null && !req.warehouseCode.isBlank())
                ? req.warehouseCode.trim()
                : UUID.randomUUID().toString();
        rec.hubName = req.hubName;
        rec.warehouseCode = rec.id;
        rec.licenseNumber = req.licenseNumber;
        rec.city = req.city;
        rec.coldChainSupported = req.coldChainSupported;
        rec.capacityUnits = req.capacityUnits > 0 ? req.capacityUnits : 25000;
        rec.contactEmail = email;
        rec.password = (req.password == null || req.password.isBlank()) ? "Warehouse@123" : req.password;
        rec.status = (req.status == null || req.status.isBlank()) ? "ACTIVE" : req.status.toUpperCase(Locale.ROOT);
        store.warehouses.add(rec);
        save(store);
        return ResponseEntity.status(HttpStatus.CREATED).body(sanitizeWarehouse(rec));
    }

    @PatchMapping("/warehouses/{id}/status")
    public ResponseEntity<?> setWarehouseStatus(
            @RequestHeader(value = "X-User-Role", defaultValue = "ADMIN") String role,
            @PathVariable String id,
            @RequestBody StatusRequest req
    ) {
        if (!isAdmin(role)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ADMIN role required"));
        }
        RegistryStore store = load();
        for (WarehouseRecord w : store.warehouses) {
            if (w.id.equals(id)) {
                w.status = req.status().toUpperCase(Locale.ROOT);
                save(store);
                return ResponseEntity.ok(sanitizeWarehouse(w));
            }
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Warehouse not found"));
    }

    private Map<String, Object> sanitizePharmacy(PharmacyRecord p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id);
        m.put("legalName", p.legalName);
        m.put("branchCode", p.branchCode);
        m.put("licenseNumber", p.licenseNumber);
        m.put("city", p.city);
        m.put("contactEmail", p.contactEmail);
        m.put("status", p.status);
        m.put("kycStatus", p.kycStatus);
        m.put("creditLimit", p.creditLimit);
        m.put("availableCredit", p.availableCredit);
        return m;
    }

    private Map<String, Object> sanitizeWarehouse(WarehouseRecord w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.id);
        m.put("hubName", w.hubName);
        m.put("warehouseCode", w.warehouseCode);
        m.put("licenseNumber", w.licenseNumber);
        m.put("city", w.city);
        m.put("coldChainSupported", w.coldChainSupported);
        m.put("capacityUnits", w.capacityUnits);
        m.put("contactEmail", w.contactEmail);
        m.put("status", w.status);
        return m;
    }
}
