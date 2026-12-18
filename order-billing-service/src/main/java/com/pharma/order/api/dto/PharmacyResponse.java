package com.pharma.order.api.dto;

import com.pharma.order.domain.PharmacyAccount;
import com.pharma.order.domain.PharmacyKycStatus;
import java.math.BigDecimal;
import java.util.UUID;

public record PharmacyResponse(
        UUID id,
        String legalName,
        String branchCode,
        String drugLicenseNumber,
        String gstin,
        PharmacyKycStatus kycStatus,
        BigDecimal creditLimit,
        BigDecimal activeCreditHold,
        BigDecimal availableCredit
) {
    public static PharmacyResponse from(PharmacyAccount p) {
        return new PharmacyResponse(
                p.getId(),
                p.getLegalName(),
                p.getBranchCode(),
                p.getDrugLicenseNumber(),
                p.getGstin(),
                p.getKycStatus(),
                p.getCreditLimit(),
                p.getActiveCreditHold(),
                p.getAvailableCredit()
        );
    }
}