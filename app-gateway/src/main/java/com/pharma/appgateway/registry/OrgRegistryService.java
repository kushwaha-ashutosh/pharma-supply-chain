package com.pharma.appgateway.registry;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OrgRegistryService {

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

    public record AuthAccount(
            String username,
            String password,
            String displayName,
            String role,
            String scopeId,
            String scopeLabel,
            String status
    ) {}

    public record RegisterPharmacyRequest(
            String legalName,
            String branchCode,
            String licenseNumber,
            String city,
            String contactEmail,
            String password,
            Double creditLimit
    ) {}

    public record RegisterWarehouseRequest(
            String hubName,
            String warehouseCode,
            String licenseNumber,
            String city,
            Boolean coldChainSupported,
            Integer capacityUnits,
            String contactEmail,
            String password
    ) {}

    private final ObjectMapper mapper = new ObjectMapper();
    private final Path storePath;

    public OrgRegistryService() {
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
            throw new IllegalStateException("Failed to load org-registry.json", ex);
        }
    }

    private synchronized void save(RegistryStore store) {
        try {
            if (storePath.getParent() != null) {
                Files.createDirectories(storePath.getParent());
            }
            mapper.writeValue(storePath.toFile(), store);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to save org-registry.json", ex);
        }
    }

    public AuthAccount findAccount(String username) {
        if (username == null) return null;
        String norm = username.trim().toLowerCase(Locale.ROOT);
        RegistryStore store = load();
        for (PharmacyRecord p : store.pharmacies) {
            if (p.contactEmail != null && p.contactEmail.equalsIgnoreCase(norm)) {
                return new AuthAccount(
                        p.contactEmail,
                        p.password,
                        p.legalName + " (" + p.branchCode + ")",
                        "PHARMACY_BUYER",
                        p.id,
                        p.legalName + " - " + p.branchCode,
                        p.status
                );
            }
        }
        for (WarehouseRecord w : store.warehouses) {
            if (w.contactEmail != null && w.contactEmail.equalsIgnoreCase(norm)) {
                return new AuthAccount(
                        w.contactEmail,
                        w.password,
                        w.hubName + " (" + w.warehouseCode + ")",
                        "WAREHOUSE_OPS",
                        w.id,
                        w.hubName + (w.coldChainSupported ? " (2C-8C)" : " (Ambient)"),
                        w.status
                );
            }
        }
        return null;
    }

    public boolean isEntityActive(String role, String scopeId) {
        RegistryStore store = load();
        if ("PHARMACY_BUYER".equals(role)) {
            return store.pharmacies.stream().anyMatch(p -> p.id.equals(scopeId) && "ACTIVE".equalsIgnoreCase(p.status));
        }
        if ("WAREHOUSE_OPS".equals(role)) {
            return store.warehouses.stream().anyMatch(w -> w.id.equals(scopeId) && "ACTIVE".equalsIgnoreCase(w.status));
        }
        return false;
    }

    public PharmacyRecord registerPharmacy(RegisterPharmacyRequest req) {
        RegistryStore store = load();
        String email = req.contactEmail().trim().toLowerCase(Locale.ROOT);
        boolean dup = store.pharmacies.stream().anyMatch(p ->
                (p.contactEmail != null && p.contactEmail.equalsIgnoreCase(email))
                        || (req.branchCode() != null && req.branchCode().equalsIgnoreCase(p.branchCode)));
        if (dup) {
            throw new IllegalArgumentException("Pharmacy email or branch code already registered");
        }
        PharmacyRecord rec = new PharmacyRecord();
        rec.id = UUID.randomUUID().toString();
        rec.legalName = req.legalName().trim();
        rec.branchCode = req.branchCode().trim();
        rec.licenseNumber = req.licenseNumber() == null ? "" : req.licenseNumber().trim();
        rec.city = req.city() == null ? "" : req.city().trim();
        rec.contactEmail = email;
        rec.password = req.password();
        rec.status = "PENDING_APPROVAL";
        rec.kycStatus = "PENDING";
        rec.creditLimit = (req.creditLimit() != null && req.creditLimit() > 0) ? req.creditLimit() : 100000;
        rec.availableCredit = rec.creditLimit;
        store.pharmacies.add(rec);
        save(store);
        return rec;
    }

    public WarehouseRecord registerWarehouse(RegisterWarehouseRequest req) {
        RegistryStore store = load();
        String email = req.contactEmail().trim().toLowerCase(Locale.ROOT);
        boolean dup = store.warehouses.stream().anyMatch(w ->
                (w.contactEmail != null && w.contactEmail.equalsIgnoreCase(email))
                        || (req.warehouseCode() != null && req.warehouseCode().equalsIgnoreCase(w.warehouseCode)));
        if (dup) {
            throw new IllegalArgumentException("Warehouse email or code already registered");
        }
        WarehouseRecord rec = new WarehouseRecord();
        rec.id = req.warehouseCode().trim();
        rec.hubName = req.hubName().trim();
        rec.warehouseCode = rec.id;
        rec.licenseNumber = req.licenseNumber() == null ? "" : req.licenseNumber().trim();
        rec.city = req.city() == null ? "" : req.city().trim();
        rec.coldChainSupported = req.coldChainSupported() == null || req.coldChainSupported();
        rec.capacityUnits = (req.capacityUnits() != null && req.capacityUnits() > 0) ? req.capacityUnits() : 25000;
        rec.contactEmail = email;
        rec.password = req.password();
        rec.status = "PENDING_APPROVAL";
        store.warehouses.add(rec);
        save(store);
        return rec;
    }
}