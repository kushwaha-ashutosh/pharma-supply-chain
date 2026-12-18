package com.pharma.catalog.service;

import com.pharma.catalog.domain.Medicine;
import com.pharma.catalog.repository.MedicineRepository;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogPricingService {

    private final MedicineRepository medicineRepository;

    public CatalogPricingService(MedicineRepository medicineRepository) {
        this.medicineRepository = medicineRepository;
    }

    public List<Medicine> findAll() {
        return medicineRepository.findAll();
    }

    public Medicine findById(UUID id) {
        return medicineRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Medicine not found: " + id));
    }

    @Transactional
    public Medicine createMedicine(
            UUID id,
            String sku,
            String name,
            String dosageForm,
            boolean coldChainRequired,
            BigDecimal minTempCelsius,
            BigDecimal maxTempCelsius,
            BigDecimal baseUnitPrice,
            int bulkDiscountThreshold,
            BigDecimal bulkUnitPrice) {
        if (baseUnitPrice == null || baseUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Base unit price must be greater than zero");
        }
        if (bulkUnitPrice == null || bulkUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Bulk unit price must be greater than zero");
        }
        if (bulkDiscountThreshold < 1) {
            throw new IllegalArgumentException("Bulk discount threshold must be at least 1");
        }

        BigDecimal minTemp = coldChainRequired
                ? (minTempCelsius != null ? minTempCelsius : new BigDecimal("2.0"))
                : null;
        BigDecimal maxTemp = coldChainRequired
                ? (maxTempCelsius != null ? maxTempCelsius : new BigDecimal("8.0"))
                : null;

        Medicine medicine = new Medicine(
                id != null ? id : UUID.randomUUID(),
                sku.trim(),
                name.trim(),
                dosageForm != null && !dosageForm.isBlank() ? dosageForm.trim() : "VIAL",
                coldChainRequired,
                minTemp,
                maxTemp,
                baseUnitPrice,
                bulkDiscountThreshold,
                bulkUnitPrice);
        return medicineRepository.save(medicine);
    }

    @Transactional
    public Medicine updatePricing(UUID id, BigDecimal baseUnitPrice, int bulkDiscountThreshold, BigDecimal bulkUnitPrice) {
        if (baseUnitPrice == null || baseUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Base unit price must be greater than zero");
        }
        if (bulkUnitPrice == null || bulkUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Bulk unit price must be greater than zero");
        }
        if (bulkDiscountThreshold < 1) {
            throw new IllegalArgumentException("Bulk discount threshold must be at least 1");
        }
        Medicine medicine = findById(id);
        medicine.updatePricing(baseUnitPrice, bulkDiscountThreshold, bulkUnitPrice);
        return medicineRepository.save(medicine);
    }

    public Map<String, Object> calculateQuote(UUID medicineId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be at least 1");
        }
        Medicine medicine = findById(medicineId);
        boolean bulkApplied = quantity >= medicine.getBulkDiscountThreshold();
        BigDecimal effectiveUnitPrice = bulkApplied
                ? medicine.getBulkUnitPrice()
                : medicine.getBaseUnitPrice();
        BigDecimal totalPrice = effectiveUnitPrice.multiply(BigDecimal.valueOf(quantity));

        Map<String, Object> quote = new LinkedHashMap<>();
        quote.put("medicineId", medicine.getId());
        quote.put("sku", medicine.getSku());
        quote.put("name", medicine.getName());
        quote.put("coldChainRequired", medicine.getColdChainRequired());
        quote.put("quantity", quantity);
        quote.put("bulkDiscountApplied", bulkApplied);
        quote.put("effectiveUnitPrice", effectiveUnitPrice);
        quote.put("totalPrice", totalPrice);
        return quote;
    }
}