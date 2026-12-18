package com.pharma.shipment.controller;

import com.pharma.shipment.domain.AuditTrailEntry;
import com.pharma.shipment.domain.ShipmentOrder;
import com.pharma.shipment.repository.AuditTrailEntryRepository;
import com.pharma.shipment.repository.ShipmentOrderRepository;
import com.pharma.shipment.security.ShipmentRoleGuard;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ShipmentAuditController {

    private final ShipmentOrderRepository shipmentOrderRepository;
    private final AuditTrailEntryRepository auditTrailEntryRepository;
    private final ShipmentRoleGuard roleGuard;

    public ShipmentAuditController(
            ShipmentOrderRepository shipmentOrderRepository,
            AuditTrailEntryRepository auditTrailEntryRepository,
            ShipmentRoleGuard roleGuard) {
        this.shipmentOrderRepository = shipmentOrderRepository;
        this.auditTrailEntryRepository = auditTrailEntryRepository;
        this.roleGuard = roleGuard;
    }

    @GetMapping("/shipments")
    public List<ShipmentOrder> listShipments(
            @RequestHeader(value = ShipmentRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return shipmentOrderRepository.findAll();
    }

    @GetMapping("/audits")
    public List<AuditTrailEntry> listAudits(
            @RequestHeader(value = ShipmentRoleGuard.ROLE_HEADER, required = false) String roleHeader) {
        roleGuard.requireValidRole(roleHeader);
        return auditTrailEntryRepository.findAllByOrderByRecordedAtDesc();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> handleForbidden(SecurityException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", ex.getMessage()));
    }
}