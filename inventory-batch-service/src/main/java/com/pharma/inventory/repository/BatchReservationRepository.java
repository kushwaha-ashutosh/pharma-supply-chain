package com.pharma.inventory.repository;

import com.pharma.inventory.domain.BatchReservation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchReservationRepository extends JpaRepository<BatchReservation, UUID> {

    boolean existsByOrderId(UUID orderId);
}
