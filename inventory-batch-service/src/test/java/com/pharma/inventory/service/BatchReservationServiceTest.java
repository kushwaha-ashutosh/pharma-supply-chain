package com.pharma.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.pharma.inventory.domain.MedicineBatch;
import com.pharma.inventory.domain.OutboxEvent;
import com.pharma.inventory.repository.BatchReservationRepository;
import com.pharma.inventory.repository.MedicineBatchRepository;
import com.pharma.inventory.repository.OutboxEventRepository;
import com.pharma.inventory.repository.ProcessedEventRepository;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BatchReservationServiceTest {

    @Test
    void reservesEarliestExpiryBatchAndSkipsDuplicateEvent() throws Exception {
        MedicineBatchRepository batchRepo = mock(MedicineBatchRepository.class);
        BatchReservationRepository reservationRepo = mock(BatchReservationRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID medicineId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        MedicineBatch earlierBatch = newBatch(UUID.randomUUID(), "BATCH-EARLY", medicineId, 20, LocalDate.now().plusDays(30));
        MedicineBatch laterBatch = newBatch(UUID.randomUUID(), "BATCH-LATE", medicineId, 50, LocalDate.now().plusDays(120));

        when(processedRepo.existsById(eventId)).thenReturn(false, true);
        when(reservationRepo.existsByOrderId(orderId)).thenReturn(false);
        when(batchRepo.findByMedicineIdAndExpiryDateGreaterThanEqualOrderByExpiryDateAsc(any(), any()))
                .thenReturn(List.of(earlierBatch, laterBatch));

        BatchReservationService service = new BatchReservationService(
                batchRepo, reservationRepo, outboxRepo, processedRepo, new ObjectMapper());

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode evt = mapper.createObjectNode();
        evt.put("eventId", eventId.toString());
        evt.put("orderId", orderId.toString());
        evt.put("medicineId", medicineId.toString());
        evt.put("quantity", 5);

        service.handleOrderPlaced(evt);
        service.handleOrderPlaced(evt);

        assertEquals(15, earlierBatch.getAvailableQuantity());
        assertEquals(5, earlierBatch.getReservedQuantity());
        assertEquals(50, laterBatch.getAvailableQuantity());

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo, times(1)).save(outboxCaptor.capture());
        assertEquals("BatchReserved", outboxCaptor.getValue().getEventType());
        assertTrue(outboxCaptor.getValue().getPayload().contains(earlierBatch.getId().toString()));
    }

    @Test
    void skipsRecalledBatchAndReservesNextEligibleBatch() throws Exception {
        MedicineBatchRepository batchRepo = mock(MedicineBatchRepository.class);
        BatchReservationRepository reservationRepo = mock(BatchReservationRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID medicineId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        MedicineBatch recalledBatch = newBatch(UUID.randomUUID(), "BATCH-RECALLED", medicineId, 100, LocalDate.now().plusDays(15));
        recalledBatch.quarantineAndRecall("Quality hold");

        MedicineBatch healthyBatch = newBatch(UUID.randomUUID(), "BATCH-HEALTHY", medicineId, 40, LocalDate.now().plusDays(90));

        when(processedRepo.existsById(any())).thenReturn(false);
        when(reservationRepo.existsByOrderId(orderId)).thenReturn(false);
        when(batchRepo.findByMedicineIdAndExpiryDateGreaterThanEqualOrderByExpiryDateAsc(any(), any()))
                .thenReturn(List.of(recalledBatch, healthyBatch));

        BatchReservationService service = new BatchReservationService(
                batchRepo, reservationRepo, outboxRepo, processedRepo, new ObjectMapper());

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode evt = mapper.createObjectNode();
        evt.put("eventId", UUID.randomUUID().toString());
        evt.put("orderId", orderId.toString());
        evt.put("medicineId", medicineId.toString());
        evt.put("quantity", 10);

        service.handleOrderPlaced(evt);

        assertEquals(0, recalledBatch.getReservedQuantity());
        assertEquals(30, healthyBatch.getAvailableQuantity());
        assertEquals(10, healthyBatch.getReservedQuantity());

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo, times(1)).save(outboxCaptor.capture());
        assertEquals("BatchReserved", outboxCaptor.getValue().getEventType());
        assertTrue(outboxCaptor.getValue().getPayload().contains(healthyBatch.getId().toString()));
    }

    @Test
    void emitsFailureEventWhenStockInsufficient() {
        MedicineBatchRepository batchRepo = mock(MedicineBatchRepository.class);
        BatchReservationRepository reservationRepo = mock(BatchReservationRepository.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);

        UUID medicineId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        when(reservationRepo.existsByOrderId(orderId)).thenReturn(false);
        when(batchRepo.findByMedicineIdAndExpiryDateGreaterThanEqualOrderByExpiryDateAsc(any(), any()))
                .thenReturn(List.of());

        BatchReservationService service = new BatchReservationService(
                batchRepo, reservationRepo, outboxRepo, processedRepo, new ObjectMapper());

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode evt = mapper.createObjectNode();
        evt.put("eventId", UUID.randomUUID().toString());
        evt.put("orderId", orderId.toString());
        evt.put("medicineId", medicineId.toString());
        evt.put("quantity", 10);

        service.handleOrderPlaced(evt);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo, times(1)).save(outboxCaptor.capture());
        assertEquals("BatchReservationFailed", outboxCaptor.getValue().getEventType());
    }

    private MedicineBatch newBatch(UUID id, String batchNumber, UUID medicineId, int available, LocalDate expiry) throws Exception {
        var ctor = MedicineBatch.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        MedicineBatch b = ctor.newInstance();
        setField(b, "id", id);
        setField(b, "batchNumber", batchNumber);
        setField(b, "medicineId", medicineId);
        setField(b, "availableQuantity", available);
        setField(b, "reservedQuantity", 0);
        setField(b, "coldChainRequired", true);
        setField(b, "expiryDate", expiry);
        return b;
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field f = MedicineBatch.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}