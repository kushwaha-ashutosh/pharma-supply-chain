package com.pharma.order.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.order.domain.OrderStatus;
import com.pharma.order.domain.OutboxEvent;
import com.pharma.order.domain.PharmacyAccount;
import com.pharma.order.domain.PharmacyKycStatus;
import com.pharma.order.domain.PurchaseOrder;
import com.pharma.order.repository.OutboxEventRepository;
import com.pharma.order.repository.PharmacyAccountRepository;
import com.pharma.order.repository.ProcessedEventRepository;
import com.pharma.order.repository.PurchaseOrderRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OrderSagaServiceTest {

    @Test
    void createsOrderAndPublishesOrderPlacedOutboxEvent() {
        PurchaseOrderRepository orderRepo = mock(PurchaseOrderRepository.class);
        PharmacyAccountRepository pharmacyRepo = mock(PharmacyAccountRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID pharmacyId = UUID.randomUUID();
        PharmacyAccount activePharmacy = new PharmacyAccount(
                pharmacyId, "Apex Care Pharmacy", "BLR-01",
                "KA-BLR-20B-88412", "29AABCA1234F1Z5",
                PharmacyKycStatus.ACTIVE, new BigDecimal("50000.00"));
        when(pharmacyRepo.findById(pharmacyId)).thenReturn(Optional.of(activePharmacy));

        OrderSagaService service = new OrderSagaService(
                orderRepo, pharmacyRepo, outboxRepo, processedRepo, new ObjectMapper());

        UUID medicineId = UUID.randomUUID();
        UUID corrId = UUID.randomUUID();

        PurchaseOrder created = service.createOrder(pharmacyId, medicineId, 4, new BigDecimal("125.50"), corrId);

        assertEquals(OrderStatus.PENDING_RESERVATION, created.getStatus());
        assertEquals(new BigDecimal("502.00"), created.getTotalAmount());
        assertEquals(new BigDecimal("502.00"), activePharmacy.getActiveCreditHold());

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo, times(1)).save(outboxCaptor.capture());
        assertEquals("OrderPlaced", outboxCaptor.getValue().getEventType());
        assertTrue(outboxCaptor.getValue().getPayload().contains("\"quantity\":4"));
    }

    @Test
    void transitionsOrderOnReservedAndFailureWithDeduplication() {
        PurchaseOrderRepository orderRepo = mock(PurchaseOrderRepository.class);
        PharmacyAccountRepository pharmacyRepo = mock(PharmacyAccountRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID pharmacyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID eventReserved = UUID.randomUUID();
        UUID eventFailed = UUID.randomUUID();
        UUID corrId = UUID.randomUUID();

        PharmacyAccount activePharmacy = new PharmacyAccount(
                pharmacyId, "Apex Care Pharmacy", "BLR-01",
                "KA-BLR-20B-88412", "29AABCA1234F1Z5",
                PharmacyKycStatus.ACTIVE, new BigDecimal("50000.00"));
        activePharmacy.placeCreditHold(new BigDecimal("93.75"));

        PurchaseOrder order = new PurchaseOrder(
                orderId, "PO-12345678", pharmacyId, UUID.randomUUID(), 5, new BigDecimal("18.75"));

        when(orderRepo.findById(orderId)).thenReturn(Optional.of(order));
        when(pharmacyRepo.findById(pharmacyId)).thenReturn(Optional.of(activePharmacy));
        when(processedRepo.existsById(eventReserved)).thenReturn(false, true);
        when(processedRepo.existsById(eventFailed)).thenReturn(false);

        OrderSagaService service = new OrderSagaService(
                orderRepo, pharmacyRepo, outboxRepo, processedRepo, new ObjectMapper());

        service.handleBatchReserved(eventReserved, orderId, corrId);
        service.handleBatchReserved(eventReserved, orderId, corrId);
        assertEquals(OrderStatus.RESERVED, order.getStatus());

        service.handleBatchReservationFailed(eventFailed, orderId, "Insufficient cold-chain stock", corrId);
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(BigDecimal.ZERO, order.getCreditHoldAmount());
        assertEquals(0, BigDecimal.ZERO.compareTo(activePharmacy.getActiveCreditHold()));
        verify(outboxRepo, times(2)).save(any(OutboxEvent.class));
    }
}