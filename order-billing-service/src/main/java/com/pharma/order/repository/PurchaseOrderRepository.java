package com.pharma.order.repository;

import com.pharma.order.domain.PurchaseOrder;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();

    List<PurchaseOrder> findByPharmacyIdOrderByCreatedAtDesc(UUID pharmacyId);
}