package com.pharma.catalog.repository;

import com.pharma.catalog.domain.Medicine;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineRepository extends JpaRepository<Medicine, UUID> {
}