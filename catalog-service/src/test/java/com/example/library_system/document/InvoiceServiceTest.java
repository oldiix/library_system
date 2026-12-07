package com.example.library_system.document;

import com.example.library_system.service.OrderService;
import com.example.library_system.web.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {

    private static final AuthenticatedUser BOB = new AuthenticatedUser("bob", List.of("USER"));
    private static final AuthenticatedUser CAROL = new AuthenticatedUser("carol", List.of("USER"));

    private final OrderService orderService = mock(OrderService.class);

    private InvoiceService service(String template) {
        ReportProperties properties = TestDocuments.properties(500, template);
        return new InvoiceService(orderService,
                new InvoiceViewAssembler(TestDocuments.formats(), properties, TestDocuments.CLOCK),
                TestDocuments.renderer(), properties, TestDocuments.CLOCK);
    }

    @Test
    void ownerGetsPdfNamedByInvoiceNumber() throws IOException {
        when(orderService.getAccessibleOrder(12L, BOB)).thenReturn(OrderFixtures.orderWithDiscount());

        PdfDocument document = service("documents/invoice.ftlh").invoice(12L, BOB);

        assertThat(document.fileName()).isEqualTo("INV-000012.pdf");
        assertThat(document.source()).isEqualTo(PdfDocument.GENERATED);
        assertThat(document.sha256()).hasSize(64);
        assertThat(TestDocuments.text(document.content())).contains("INV-000012");
    }

    @Test
    void accessIsCheckedBeforeRendering() {
        when(orderService.getAccessibleOrder(12L, CAROL))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Замовлення з id 12 не знайдено"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service("documents/invoice.ftlh").invoice(12L, CAROL));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void brokenTemplateGivesErrorInsteadOfDocument() {
        when(orderService.getAccessibleOrder(12L, BOB)).thenReturn(OrderFixtures.orderWithDiscount());

        DocumentRenderingException error = assertThrows(DocumentRenderingException.class,
                () -> service("test/broken-invoice.ftlh").invoice(12L, BOB));

        assertThat(error.getTemplate()).isEqualTo("test/broken-invoice.ftlh");
    }
}
