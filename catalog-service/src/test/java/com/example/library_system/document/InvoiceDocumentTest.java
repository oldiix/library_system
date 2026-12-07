package com.example.library_system.document;

import com.example.library_system.entity.BookOrder;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceDocumentTest {

    private final InvoiceViewAssembler assembler =
            new InvoiceViewAssembler(TestDocuments.formats(), TestDocuments.properties(), TestDocuments.CLOCK);

    @Test
    void viewContainsOnlyPrintableValuesComputedInJava() {
        InvoiceView view = assembler.assemble(OrderFixtures.orderWithDiscount());

        assertThat(view.number()).isEqualTo("INV-000012");
        assertThat(view.orderNumber()).isEqualTo("ORD-000012");
        assertThat(view.orderedAt()).isEqualTo("08.12.2026 00:30");
        assertThat(view.issuedAt()).isEqualTo("08.12.2026 00:30");
        assertThat(view.timeZone()).isEqualTo("Europe/Kyiv");
        assertThat(view.subtotal()).isEqualTo("1\u00A0414,50");
        assertThat(view.hasDiscount()).isTrue();
        assertThat(view.discountRule()).isEqualTo("від 3 примірників");
        assertThat(view.discountAmount()).isEqualTo("70,73");
        assertThat(view.total()).isEqualTo("1\u00A0343,77");
        assertThat(view.lines()).hasSize(2);
        assertThat(view.lines().get(0).unitPrice()).isEqualTo("617,25");
        assertThat(view.lines().get(0).lineTotal()).isEqualTo("1\u00A0234,50");
        assertThat(view.lines().get(1).isbn()).isEqualTo("—");
    }

    @Test
    void discountRuleFollowsPercent() {
        assertThat(InvoiceViewAssembler.discountRule(10)).isEqualTo("від 5 примірників");
        assertThat(InvoiceViewAssembler.discountRule(5)).isEqualTo("від 3 примірників");
        assertThat(InvoiceViewAssembler.discountRule(0)).isEmpty();
    }

    @Test
    void invoicePdfHasHeaderLinesTotalsAndUkrainianText() throws IOException {
        byte[] pdf = TestDocuments.renderer().render("documents/invoice.ftlh",
                assembler.assemble(OrderFixtures.orderWithDiscount()));

        String text = TestDocuments.text(pdf);
        assertThat(text).contains("Рахунок № INV-000012");
        assertThat(text).contains("до замовлення № ORD-000012");
        assertThat(text).contains("Дата замовлення: 08.12.2026 00:30");
        assertThat(text).contains("Маруся Чурай");
        assertThat(text).contains("Ліна Костенко");
        assertThat(text).contains("1 234,50");
        assertThat(text).contains("Знижка 5% (від 3 примірників)");
        assertThat(text).contains("До сплати, UAH 1 343,77");
        assertThat(text).contains("Сторінка 1 з 1");
    }

    @Test
    void htmlInDataIsPrintedAsText() throws IOException {
        byte[] pdf = TestDocuments.renderer().render("documents/invoice.ftlh",
                assembler.assemble(OrderFixtures.orderWithDiscount()));

        assertThat(TestDocuments.text(pdf)).contains("<script>alert(1)</script> & Co");
    }

    @Test
    void orderWithoutDiscountHasNoDiscountRow() throws IOException {
        BookOrder order = OrderFixtures.orderWithDiscount();
        order.setDiscountPercent(0);
        order.setDiscountAmount(order.getSubtotal().subtract(order.getSubtotal()));
        order.setTotal(order.getSubtotal());

        byte[] pdf = TestDocuments.renderer().render("documents/invoice.ftlh", assembler.assemble(order));

        assertThat(TestDocuments.text(pdf)).doesNotContain("Знижка").contains("До сплати, UAH 1 414,50");
    }
}
