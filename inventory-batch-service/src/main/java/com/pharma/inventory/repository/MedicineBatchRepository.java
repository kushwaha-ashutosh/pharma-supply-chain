package com.pharma.inventory.repository;

import com.pharma.inventory.domain.MedicineBatch;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineBatchRepository extends JpaRepository<MedicineBatch, UUID> {

    List<MedicineBatch> findByMedicineIdAndExpiryDateGreaterThanEqualOrderByExpiryDateAsc(
            UUID medicineId,
            LocalDate minExpiryDate);

    List<MedicineBatch> findAllByOrderByExpiryDateAsc();
}