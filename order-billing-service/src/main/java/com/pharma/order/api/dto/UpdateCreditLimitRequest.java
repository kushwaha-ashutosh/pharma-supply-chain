package com.pharma.order.api.dto;

import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public record UpdateCreditLimitRequest(
        @DecimalMin("0.0") BigDecimal creditLimit
) {}