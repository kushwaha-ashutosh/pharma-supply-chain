package com.pharma.inventory.controller;

import com.pharma.inventory.domain.MedicineBatch;
import com.pharma.inventory.repository.MedicineBatchRepository;
import com.pharma.inventory.security.BatchRoleGuard;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batches")
public class BatchController {

    private final MedicineBatchRepository batchRepo;
    private final BatchRoleGuard roleGuard;

    public BatchController(MedicineBatchRepository batchRepo, BatchRoleGuard roleGuard) {
        this.batchRepo = batchRepo;
        this.roleGuard = roleGuard;
    }

    public record CreateBatchRequest(
            @NotNull UUID medicineId,
            @NotBlank String batchNumber,
            @Min(1) int availableQuantity,
            boolean coldChainRequired,
            @NotNull LocalDate expiryDate
    ) {
    }

    public record RecallBatchRequest(String reason) {
    }

    @GetMapping
    public List<MedicineBatch> listBatches(
            @RequestHeader(value = BatchRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return batchRepo.findAllByOrderByExpiryDateAsc();
    }

    @PostMapping
    public ResponseEntity<?> createBatch(
            @RequestHeader(value = BatchRoleGuard.ROLE_HEADER, required = false) String roleHeader,
            @Valid @RequestBody CreateBatchRequest req) {
        roleGuard.requireWarehouseRole(roleHeader);

        String trimmedBatchNumber = req.batchNumber().trim();
        MedicineBatch batch = new MedicineBatch(
                UUID.randomUUID(),
                trimmedBatchNumber,
                req.medicineId(),
                req.availableQuantity(),
                0,
                req.coldChainRequired(),
                req.expiryDate());
        MedicineBatch saved = batchRepo.saveAndFlush(batch);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/{batchId}/recall")
    @Transactional
    public ResponseEntity<?> recallBatch(
            @PathVariable UUID batchId,
            @RequestHeader(value = BatchRoleGuard.ROLE_HEADER, required = false) String roleHeader,
            @RequestBody(required = false) RecallBatchRequest req) {
        roleGuard.requireWarehouseRole(roleHeader);

        return batchRepo.findById(batchId)
                .<ResponseEntity<?>>map(batch -> {
                    batch.quarantineAndRecall(req != null ? req.reason() : null);
                    MedicineBatch saved = batchRepo.saveAndFlush(batch);
                    return ResponseEntity.ok(saved);
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Batch not found: " + batchId)));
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

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleConflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Batch number already exists or violates a database constraint"));
    }
}