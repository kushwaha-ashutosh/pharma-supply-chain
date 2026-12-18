package com.pharma.order.controller;

import com.pharma.order.api.dto.CreateOrderRequest;
import com.pharma.order.api.dto.OrderResponse;
import com.pharma.order.domain.PurchaseOrder;
import com.pharma.order.repository.PurchaseOrderRepository;
import com.pharma.order.security.OrderRoleGuard;
import com.pharma.order.service.OrderSagaService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderSagaService orderSagaService;
    private final PurchaseOrderRepository orderRepository;
    private final OrderRoleGuard roleGuard;

    public OrderController(OrderSagaService orderSagaService,
                           PurchaseOrderRepository orderRepository,
                           OrderRoleGuard roleGuard) {
        this.orderSagaService = orderSagaService;
        this.orderRepository = orderRepository;
        this.roleGuard = roleGuard;
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> listOrders(
            @RequestParam(name = "pharmacyId", required = false) UUID pharmacyId,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {

        roleGuard.requireOrderReadOrCreateRole(roleHeader);

        List<PurchaseOrder> orders = pharmacyId != null
                ? orderRepository.findByPharmacyIdOrderByCreatedAtDesc(pharmacyId)
                : orderRepository.findAllByOrderByCreatedAtDesc();

        return ResponseEntity.ok(orders.stream().map(OrderResponse::from).toList());
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader(name = "X-Correlation-Id", required = false) UUID correlationIdHeader,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {

        roleGuard.requireOrderReadOrCreateRole(roleHeader);

        UUID effectiveCorrelationId = correlationIdHeader != null
                ? correlationIdHeader
                : (request.correlationId() != null ? request.correlationId() : UUID.randomUUID());

        PurchaseOrder created = orderSagaService.createOrder(
                request.pharmacyId(),
                request.medicineId(),
                request.quantity(),
                request.unitPrice(),
                effectiveCorrelationId
        );

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(OrderResponse.from(created));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @PathVariable UUID orderId,
            @RequestHeader(name = OrderRoleGuard.ROLE_HEADER, required = false) String roleHeader) {

        roleGuard.requireOrderReadOrCreateRole(roleHeader);

        return orderRepository.findById(orderId)
                .map(order -> ResponseEntity.ok(OrderResponse.from(order)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleBadRole(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<?> handleForbidden(SecurityException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", ex.getMessage()));
    }
}