package com.pharma.order.controller;

import com.pharma.order.api.dto.OnboardPharmacyRequest;
import com.pharma.order.api.dto.PharmacyResponse;
import com.pharma.order.api.dto.UpdateCreditLimitRequest;
import com.pharma.order.api.dto.UpdateKycRequest;
import com.pharma.order.domain.PharmacyAccount;
import com.pharma.order.domain.PharmacyKycStatus;
import com.pharma.order.repository.PharmacyAccountRepository;
import com.pharma.order.security.OrderRoleGuard;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pharmacies")
public class PharmacyController {

    private final PharmacyAccountRepository pharmacyRepo;
    private final OrderRoleGuard roleGuard;

    public PharmacyController(PharmacyAccountRepository pharmacyRepo, OrderRoleGuard roleGuard) {
        this.pharmacyRepo = pharmacyRepo;
        this.roleGuard = roleGuard;
    }

    @GetMapping
    public ResponseEntity<List<PharmacyResponse>> listPharmacies(
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireOrderReadOrCreateRole(roleHeader);
        return ResponseEntity.ok(
                pharmacyRepo.findAllByOrderByLegalNameAsc().stream().map(PharmacyResponse::from).toList()
        );
    }

    @GetMapping("/{pharmacyId}")
    public ResponseEntity<PharmacyResponse> getPharmacy(
            @PathVariable UUID pharmacyId,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireOrderReadOrCreateRole(roleHeader);
        return pharmacyRepo.findById(pharmacyId)
                .map(p -> ResponseEntity.ok(PharmacyResponse.from(p)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> onboardPharmacy(
            @Valid @RequestBody OnboardPharmacyRequest req,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireOrderReadOrCreateRole(roleHeader);

        if (pharmacyRepo.existsByBranchCodeIgnoreCase(req.branchCode().trim())
                || pharmacyRepo.existsByDrugLicenseNumberIgnoreCase(req.drugLicenseNumber().trim())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Pharmacy branch code or drug license number already exists"));
        }

        UUID id = req.id() != null ? req.id() : UUID.randomUUID();
        BigDecimal initialCredit = req.creditLimit() != null ? req.creditLimit() : BigDecimal.ZERO;

        PharmacyAccount account = new PharmacyAccount(
                id,
                req.legalName().trim(),
                req.branchCode().trim(),
                req.drugLicenseNumber().trim(),
                req.gstin().trim(),
                PharmacyKycStatus.PENDING_KYC,
                initialCredit
        );
        pharmacyRepo.save(account);
        return ResponseEntity.status(HttpStatus.CREATED).body(PharmacyResponse.from(account));
    }

    @PatchMapping("/{pharmacyId}/kyc")
    @Transactional
    public ResponseEntity<?> updateKyc(
            @PathVariable UUID pharmacyId,
            @RequestBody UpdateKycRequest req,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        String role = roleGuard.normalizeOrDefault(roleHeader);
        if (!"ADMIN".equals(role)) {
            throw new SecurityException("Role " + role + " is not authorized to verify pharmacy KYC");
        }
        if (req == null || req.kycStatus() == null) {
            throw new IllegalArgumentException("kycStatus is required");
        }

        return pharmacyRepo.findById(pharmacyId)
                .<ResponseEntity<?>>map(account -> {
                    account.updateKycStatus(req.kycStatus());
                    pharmacyRepo.save(account);
                    return ResponseEntity.ok(PharmacyResponse.from(account));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PatchMapping("/{pharmacyId}/credit")
    @Transactional
    public ResponseEntity<?> updateCreditLimit(
            @PathVariable UUID pharmacyId,
            @Valid @RequestBody UpdateCreditLimitRequest req,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        String role = roleGuard.normalizeOrDefault(roleHeader);
        if (!"ADMIN".equals(role)) {
            throw new SecurityException("Role " + role + " is not authorized to adjust pharmacy credit limits");
        }

        return pharmacyRepo.findById(pharmacyId)
                .<ResponseEntity<?>>map(account -> {
                    account.updateCreditLimit(req.creditLimit());
                    pharmacyRepo.save(account);
                    return ResponseEntity.ok(PharmacyResponse.from(account));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> handleForbidden(SecurityException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", ex.getMessage()));
    }
}