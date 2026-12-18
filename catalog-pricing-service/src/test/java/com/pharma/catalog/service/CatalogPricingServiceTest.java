package com.pharma.catalog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pharma.catalog.domain.Medicine;
import com.pharma.catalog.repository.MedicineRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogPricingServiceTest {

    @Test
    void calculatesBaseAndBulkQuotes() throws Exception {
        MedicineRepository repo = mock(MedicineRepository.class);
        UUID id = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        Medicine med = newMedicine(id, "125.50", 50, "112.00");
        when(repo.findById(id)).thenReturn(Optional.of(med));

        CatalogPricingService service = new CatalogPricingService(repo);

        Map<String, Object> baseQuote = service.calculateQuote(id, 10);
        assertEquals(false, baseQuote.get("bulkDiscountApplied"));
        assertEquals(new BigDecimal("125.50"), baseQuote.get("effectiveUnitPrice"));
        assertEquals(new BigDecimal("1255.00"), baseQuote.get("totalPrice"));

        Map<String, Object> bulkQuote = service.calculateQuote(id, 50);
        assertEquals(true, bulkQuote.get("bulkDiscountApplied"));
        assertEquals(new BigDecimal("112.00"), bulkQuote.get("effectiveUnitPrice"));
        assertEquals(new BigDecimal("5600.00"), bulkQuote.get("totalPrice"));

        assertThrows(IllegalArgumentException.class, () -> service.calculateQuote(id, 0));
    }

    @Test
    void createsMedicineAndUpdatesPricing() throws Exception {
        MedicineRepository repo = mock(MedicineRepository.class);
        when(repo.save(any(Medicine.class))).thenAnswer(inv -> inv.getArgument(0));

        CatalogPricingService service = new CatalogPricingService(repo);
        Medicine created = service.createMedicine(
                null,
                "RX-TAB-001",
                "Paracetamol",
                "TABLET",
                true,
                null,
                null,
                new BigDecimal("20.00"),
                50,
                new BigDecimal("15.00"));

        assertEquals("RX-TAB-001", created.getSku());
        assertEquals("Paracetamol", created.getName());
        assertTrue(Boolean.TRUE.equals(created.getColdChainRequired()));
        assertEquals(new BigDecimal("2.0"), created.getMinTempCelsius());
        assertEquals(new BigDecimal("8.0"), created.getMaxTempCelsius());
        assertEquals(new BigDecimal("20.00"), created.getBaseUnitPrice());
        verify(repo).save(any(Medicine.class));

        when(repo.findById(created.getId())).thenReturn(Optional.of(created));
        Medicine updated = service.updatePricing(
                created.getId(),
                new BigDecimal("22.50"),
                25,
                new BigDecimal("18.00"));

        assertEquals(new BigDecimal("22.50"), updated.getBaseUnitPrice());
        assertEquals(25, updated.getBulkDiscountThreshold());
        assertEquals(new BigDecimal("18.00"), updated.getBulkUnitPrice());
    }

    private Medicine newMedicine(UUID id, String basePrice, int threshold, String bulkPrice) throws Exception {
        var ctor = Medicine.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        Medicine m = ctor.newInstance();
        setField(m, "id", id);
        setField(m, "sku", "MED-TEST");
        setField(m, "name", "Test Medicine");
        setField(m, "dosageForm", "INJECTABLE_PEN");
        setField(m, "coldChainRequired", Boolean.TRUE);
        setField(m, "baseUnitPrice", new BigDecimal(basePrice));
        setField(m, "bulkDiscountThreshold", threshold);
        setField(m, "bulkUnitPrice", new BigDecimal(bulkPrice));
        return m;
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field f = Medicine.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}