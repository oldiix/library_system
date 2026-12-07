package com.example.library_system.document;

import com.example.library_system.entity.BookOrder;
import com.example.library_system.entity.BookOrderLine;
import com.example.library_system.service.OrderPricing;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;

@Component
public class InvoiceViewAssembler {

    private final DocumentFormats formats;
    private final ReportProperties properties;
    private final Clock clock;

    public InvoiceViewAssembler(DocumentFormats formats, ReportProperties properties, Clock clock) {
        this.formats = formats;
        this.properties = properties;
        this.clock = clock;
    }

    public InvoiceView assemble(BookOrder order) {
        List<InvoiceLineView> lines = order.getLines().stream().map(this::line).toList();
        int percent = order.getDiscountPercent();
        return new InvoiceView(
                invoiceNumber(order.getId()),
                orderNumber(order.getId()),
                properties.issuer(),
                order.getCustomer(),
                formats.dateTime(order.getOrderedAtUtc().toInstant(ZoneOffset.UTC)),
                formats.dateTime(clock.instant()),
                formats.zoneName(),
                order.getCurrency(),
                lines,
                order.getTotalQuantity(),
                formats.money(order.getSubtotal()),
                percent,
                discountRule(percent),
                formats.money(order.getDiscountAmount()),
                percent > 0,
                formats.money(order.getTotal()));
    }

    public static String invoiceNumber(Long orderId) {
        return String.format("INV-%06d", orderId);
    }

    public static String orderNumber(Long orderId) {
        return String.format("ORD-%06d", orderId);
    }

    static String discountRule(int percent) {
        if (percent >= OrderPricing.BIG_DISCOUNT_PERCENT) {
            return "від " + OrderPricing.BIG_DISCOUNT_FROM + " примірників";
        }
        if (percent > 0) {
            return "від " + OrderPricing.SMALL_DISCOUNT_FROM + " примірників";
        }
        return "";
    }

    private InvoiceLineView line(BookOrderLine line) {
        return new InvoiceLineView(line.getLineNo(), line.getTitle(), line.getAuthorName(),
                formats.text(line.getIsbn()), formats.money(line.getUnitPrice()), line.getQuantity(),
                formats.money(line.getLineTotal()));
    }
}
