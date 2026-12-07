package com.example.library_system.document;

import com.example.library_system.entity.BookOrder;
import com.example.library_system.entity.BookOrderLine;
import com.example.library_system.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class OrderFixtures {

    private OrderFixtures() {
    }

    public static BookOrder orderWithDiscount() {
        BookOrder order = new BookOrder();
        order.setId(12L);
        order.setCustomer("bob");
        order.setStatus(OrderStatus.CREATED);
        order.setOrderedAtUtc(LocalDateTime.of(2026, 12, 7, 22, 30));
        order.setCurrency("UAH");
        order.addLine(line("Маруся Чурай", "Ліна Костенко", "978-966-00-0001-0", "617.25", 2));
        order.addLine(line("<script>alert(1)</script> & Co", "Леся Українка", null, "180.00", 1));
        order.setTotalQuantity(3);
        order.setSubtotal(new BigDecimal("1414.50"));
        order.setDiscountPercent(5);
        order.setDiscountAmount(new BigDecimal("70.73"));
        order.setTotal(new BigDecimal("1343.77"));
        return order;
    }

    private static BookOrderLine line(String title, String author, String isbn, String price, int quantity) {
        BookOrderLine line = new BookOrderLine();
        line.setBookId(1L);
        line.setTitle(title);
        line.setAuthorName(author);
        line.setIsbn(isbn);
        line.setUnitPrice(new BigDecimal(price));
        line.setQuantity(quantity);
        line.setLineTotal(new BigDecimal(price).multiply(BigDecimal.valueOf(quantity)));
        return line;
    }
}
