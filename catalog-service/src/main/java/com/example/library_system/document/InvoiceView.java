package com.example.library_system.document;

import java.util.List;

public record InvoiceView(String number, String orderNumber, String issuer, String customer,
                          String orderedAt, String issuedAt, String timeZone, String currency,
                          List<InvoiceLineView> lines, int totalQuantity, String subtotal,
                          int discountPercent, String discountRule, String discountAmount,
                          boolean hasDiscount, String total) {
}
