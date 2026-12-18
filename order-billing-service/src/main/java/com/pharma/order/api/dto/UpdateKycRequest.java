package com.pharma.order.api.dto;

import com.pharma.order.domain.PharmacyKycStatus;

public record UpdateKycRequest(PharmacyKycStatus kycStatus) {}