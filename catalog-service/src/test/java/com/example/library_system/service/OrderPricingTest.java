package com.example.library_system.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderPricingTest {

    @Test
    void noDiscountForTwoCopies() {
        OrderPricing.Totals totals = OrderPricing.calculate(List.of(line("250.00", 2)));

        assertThat(totals.totalQuantity()).isEqualTo(2);
        assertThat(totals.subtotal()).isEqualByComparingTo("500.00");
        assertThat(totals.discountPercent()).isZero();
        assertThat(totals.discountAmount()).isEqualByComparingTo("0.00");
        assertThat(totals.total()).isEqualByComparingTo("500.00");
    }

    @Test
    void fivePercentFromThreeCopiesAcrossLines() {
        OrderPricing.Totals totals = OrderPricing.calculate(List.of(line("250.00", 2), line("180.00", 1)));

        assertThat(totals.totalQuantity()).isEqualTo(3);
        assertThat(totals.subtotal()).isEqualByComparingTo("680.00");
        assertThat(totals.discountPercent()).isEqualTo(5);
        assertThat(totals.discountAmount()).isEqualByComparingTo("34.00");
        assertThat(totals.total()).isEqualByComparingTo("646.00");
    }

    @Test
    void tenPercentFromFiveCopies() {
        OrderPricing.Totals totals = OrderPricing.calculate(List.of(line("199.90", 5)));

        assertThat(totals.subtotal()).isEqualByComparingTo("999.50");
        assertThat(totals.discountPercent()).isEqualTo(10);
        assertThat(totals.discountAmount()).isEqualByComparingTo("99.95");
        assertThat(totals.total()).isEqualByComparingTo("899.55");
    }

    @Test
    void discountIsRoundedHalfUpToKopecks() {
        OrderPricing.Totals totals = OrderPricing.calculate(List.of(line("33.33", 3)));

        assertThat(totals.subtotal()).isEqualByComparingTo("99.99");
        assertThat(totals.discountAmount()).isEqualByComparingTo("5.00");
        assertThat(totals.total()).isEqualByComparingTo("94.99");
        assertThat(totals.total().scale()).isEqualTo(2);
    }

    @Test
    void thresholdsAreInclusive() {
        assertThat(OrderPricing.discountPercent(2)).isZero();
        assertThat(OrderPricing.discountPercent(3)).isEqualTo(5);
        assertThat(OrderPricing.discountPercent(4)).isEqualTo(5);
        assertThat(OrderPricing.discountPercent(5)).isEqualTo(10);
        assertThat(OrderPricing.discountPercent(50)).isEqualTo(10);
    }

    @Test
    void lineTotalHasTwoDecimals() {
        assertThat(OrderPricing.lineTotal(new BigDecimal("12.5"), 3)).isEqualByComparingTo("37.50");
        assertThat(OrderPricing.lineTotal(new BigDecimal("12.5"), 3).scale()).isEqualTo(2);
    }

    private static OrderPricing.Line line(String price, int quantity) {
        return new OrderPricing.Line(new BigDecimal(price), quantity);
    }
}
