package com.example.library_system.dto;

import java.math.BigDecimal;

public record OrderLineResponse(int lineNo, Long bookId, String title, String isbn, String authorName,
                                BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
}
