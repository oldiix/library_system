package com.example.library_system.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class OrderPricing {

    public static final int SMALL_DISCOUNT_FROM = 3;
    public static final int SMALL_DISCOUNT_PERCENT = 5;
    public static final int BIG_DISCOUNT_FROM = 5;
    public static final int BIG_DISCOUNT_PERCENT = 10;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private OrderPricing() {
    }

    public static BigDecimal lineTotal(BigDecimal unitPrice, int quantity) {
        return money(unitPrice.multiply(BigDecimal.valueOf(quantity)));
    }

    public static int discountPercent(int totalQuantity) {
        if (totalQuantity >= BIG_DISCOUNT_FROM) {
            return BIG_DISCOUNT_PERCENT;
        }
        if (totalQuantity >= SMALL_DISCOUNT_FROM) {
            return SMALL_DISCOUNT_PERCENT;
        }
        return 0;
    }

    public static Totals calculate(List<Line> lines) {
        int totalQuantity = lines.stream().mapToInt(Line::quantity).sum();
        BigDecimal subtotal = money(lines.stream()
                .map(line -> lineTotal(line.unitPrice(), line.quantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        int percent = discountPercent(totalQuantity);
        BigDecimal discount = money(subtotal.multiply(BigDecimal.valueOf(percent)).divide(HUNDRED));
        return new Totals(totalQuantity, subtotal, percent, discount, money(subtotal.subtract(discount)));
    }

    static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public record Line(BigDecimal unitPrice, int quantity) {
    }

    public record Totals(int totalQuantity, BigDecimal subtotal, int discountPercent,
                         BigDecimal discountAmount, BigDecimal total) {
    }
}
