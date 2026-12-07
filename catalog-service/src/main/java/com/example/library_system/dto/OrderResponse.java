package com.example.library_system.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, String customer, String status, Instant orderedAt, String currency,
                            int totalQuantity, BigDecimal subtotal, int discountPercent,
                            BigDecimal discountAmount, BigDecimal total, List<OrderLineResponse> lines) {
}
