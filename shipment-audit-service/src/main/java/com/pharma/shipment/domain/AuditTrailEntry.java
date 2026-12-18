package com.pharma.shipment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "audit_trail_entries")
public class AuditTrailEntry {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "action_taken", nullable = false, length = 64)
    private String actionTaken;

    @Column(name = "details", nullable = false, length = 512)
    private String details;

    @Column(name = "recorded_at", nullable = false)
    private OffsetDateTime recordedAt;

    protected AuditTrailEntry() {
    }

    public AuditTrailEntry(
            UUID id,
            UUID orderId,
            UUID eventId,
            UUID correlationId,
            String eventType,
            String actionTaken,
            String details) {
        this.id = id;
        this.orderId = orderId;
        this.eventId = eventId;
        this.correlationId = correlationId;
        this.eventType = eventType;
        this.actionTaken = actionTaken;
        this.details = details;
        this.recordedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getActionTaken() {
        return actionTaken;
    }

    public String getDetails() {
        return details;
    }

    public OffsetDateTime getRecordedAt() {
        return recordedAt;
    }
}