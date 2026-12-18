package com.pharma.order.repository;

import com.pharma.order.domain.PharmacyAccount;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PharmacyAccountRepository extends JpaRepository<PharmacyAccount, UUID> {
    List<PharmacyAccount> findAllByOrderByLegalNameAsc();
    boolean existsByBranchCodeIgnoreCase(String branchCode);
    boolean existsByDrugLicenseNumberIgnoreCase(String drugLicenseNumber);
}