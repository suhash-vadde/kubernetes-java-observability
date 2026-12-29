package com.suhash.observability.api;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(String orderId, String customerId, String sku,
                            int quantity, BigDecimal amount, String status, Instant createdAt) {}
