package com.pharma.order.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.UUID;

public record OnboardPharmacyRequest(
        UUID id,
        @NotBlank String legalName,
        @NotBlank String branchCode,
        @NotBlank String drugLicenseNumber,
        @NotBlank String gstin,
        @DecimalMin("0.0") BigDecimal creditLimit
) {}