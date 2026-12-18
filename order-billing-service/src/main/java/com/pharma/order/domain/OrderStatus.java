package com.pharma.order.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public enum OrderStatus {
    PENDING_RESERVATION,
    RESERVED,
    DISPATCHED,
    DELIVERED,
    CANCELLED
}