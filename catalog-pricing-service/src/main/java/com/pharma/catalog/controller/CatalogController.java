package com.pharma.catalog.controller;

import com.pharma.catalog.domain.Medicine;
import com.pharma.catalog.security.CatalogRoleGuard;
import com.pharma.catalog.service.CatalogPricingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/medicines")
public class CatalogController {

    private final CatalogPricingService catalogPricingService;
    private final CatalogRoleGuard roleGuard;

    public CatalogController(CatalogPricingService catalogPricingService, CatalogRoleGuard roleGuard) {
        this.catalogPricingService = catalogPricingService;
        this.roleGuard = roleGuard;
    }

    public record CreateMedicineRequest(
            UUID id,
            @NotBlank String sku,
            @NotBlank String name,
            String dosageForm,
            boolean coldChainRequired,
            BigDecimal minTempCelsius,
            BigDecimal maxTempCelsius,
            @NotNull @DecimalMin("0.01") BigDecimal baseUnitPrice,
            @Min(1) int bulkDiscountThreshold,
            @NotNull @DecimalMin("0.01") BigDecimal bulkUnitPrice
    ) {
    }

    public record UpdatePricingRequest(
            @NotNull @DecimalMin("0.01") BigDecimal baseUnitPrice,
            @Min(1) int bulkDiscountThreshold,
            @NotNull @DecimalMin("0.01") BigDecimal bulkUnitPrice
    ) {
    }

    @GetMapping
    public List<Medicine> listMedicines(
            @RequestHeader(value = CatalogRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return catalogPricingService.findAll();
    }

    @GetMapping("/{id}")
    public Medicine getMedicine(
            @PathVariable UUID id,
            @RequestHeader(value = CatalogRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return catalogPricingService.findById(id);
    }

    @GetMapping("/{id}/quote")
    public Map<String, Object> quote(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") int quantity,
            @RequestHeader(value = CatalogRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return catalogPricingService.calculateQuote(id, quantity);
    }

    @PostMapping
    public ResponseEntity<Medicine> createMedicine(
            @RequestHeader(value = CatalogRoleGuard.ROLE_HEADER, required = false) String roleHeader,
            @Valid @RequestBody CreateMedicineRequest req) {
        roleGuard.requireAdminRole(roleHeader);
        Medicine created = catalogPricingService.createMedicine(
                req.id(),
                req.sku(),
                req.name(),
                req.dosageForm(),
                req.coldChainRequired(),
                req.minTempCelsius(),
                req.maxTempCelsius(),
                req.baseUnitPrice(),
                req.bulkDiscountThreshold(),
                req.bulkUnitPrice());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{id}/pricing")
    public Medicine updatePricing(
            @PathVariable UUID id,
            @RequestHeader(value = CatalogRoleGuard.ROLE_HEADER, required = false) String roleHeader,
            @Valid @RequestBody UpdatePricingRequest req) {
        roleGuard.requireAdminRole(roleHeader);
        return catalogPricingService.updatePricing(
                id, req.baseUnitPrice(), req.bulkDiscountThreshold(), req.bulkUnitPrice());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<?> handleNotFound(NoSuchElementException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> handleForbidden(SecurityException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleConflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Medicine SKU or ID already exists"));
    }
}