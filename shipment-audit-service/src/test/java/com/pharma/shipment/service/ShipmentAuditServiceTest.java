package com.pharma.shipment.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pharma.shipment.repository.AuditTrailEntryRepository;
import com.pharma.shipment.repository.OutboxEventRepository;
import com.pharma.shipment.repository.ProcessedEventRepository;
import com.pharma.shipment.repository.ShipmentOrderRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShipmentAuditServiceTest {

    @Test
    void schedulesShipmentOnceAndDeduplicatesReplay() {
        ShipmentOrderRepository shipmentRepo = mock(ShipmentOrderRepository.class);
        AuditTrailEntryRepository auditRepo = mock(AuditTrailEntryRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID pharmacyId = UUID.randomUUID();
        UUID medicineId = UUID.randomUUID();
        UUID corrId = UUID.randomUUID();

        when(shipmentRepo.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(shipmentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(processedRepo.existsById(eventId)).thenReturn(false, true);

        ShipmentAuditService service = new ShipmentAuditService(
                shipmentRepo, auditRepo, outboxRepo, processedRepo, new ObjectMapper());

        service.handleOrderReserved(eventId, orderId, pharmacyId, medicineId, 5, corrId);
        service.handleOrderReserved(eventId, orderId, pharmacyId, medicineId, 5, corrId);

        verify(shipmentRepo, times(1)).save(any());
        verify(auditRepo, times(1)).save(any());
        verify(outboxRepo, times(1)).save(any());
        verify(processedRepo, times(1)).save(any());
    }
}