package com.suhash.observability.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record OrderRequest(
        @NotBlank String customerId,
        @NotBlank String sku,
        @Min(1) @Max(100) int quantity,
        @DecimalMin(value = "0.01") BigDecimal amount) {}
