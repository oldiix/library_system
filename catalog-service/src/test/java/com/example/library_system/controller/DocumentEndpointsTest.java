package com.example.library_system.controller;

import com.example.library_system.document.BookCsvExporter;
import com.example.library_system.document.BooksReportService;
import com.example.library_system.document.InvoiceService;
import com.example.library_system.document.InvoiceViewAssembler;
import com.example.library_system.document.OrderFixtures;
import com.example.library_system.document.PdfDocument;
import com.example.library_system.document.ReportProperties;
import com.example.library_system.document.ReportTooLargeException;
import com.example.library_system.document.StockReportDocumentService;
import com.example.library_system.document.TestDocuments;
import com.example.library_system.service.OrderService;
import com.example.library_system.web.CurrentUserArgumentResolver;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DocumentEndpointsTest {

    private static final TestingAuthenticationToken BOB = new TestingAuthenticationToken("bob", null, "ROLE_USER");
    private static final TestingAuthenticationToken ALICE = new TestingAuthenticationToken("alice", null, "ROLE_ADMIN");

    private final OrderService orderService = mock(OrderService.class);
    private final BooksReportService booksReportService = mock(BooksReportService.class);
    private final BookCsvExporter csvExporter = mock(BookCsvExporter.class);
    private final StockReportDocumentService stockDocuments = mock(StockReportDocumentService.class);

    private MockMvc mockMvc(String invoiceTemplate) {
        ReportProperties properties = TestDocuments.properties(500, invoiceTemplate);
        InvoiceService invoiceService = new InvoiceService(orderService,
                new InvoiceViewAssembler(TestDocuments.formats(), properties, TestDocuments.CLOCK),
                TestDocuments.renderer(), properties, TestDocuments.CLOCK);
        return MockMvcBuilders.standaloneSetup(new InvoiceController(invoiceService),
                        new BooksReportController(booksReportService, csvExporter, TestDocuments.CLOCK),
                        new StockReportDocumentController(stockDocuments))
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .setControllerAdvice(new DocumentErrorHandler())
                .build();
    }

    @Test
    void invoiceIsReturnedInlineAsPdf() throws Exception {
        when(orderService.getAccessibleOrder(eq(12L), any())).thenReturn(OrderFixtures.orderWithDiscount());

        MvcResult result = mockMvc("documents/invoice.ftlh").perform(get("/api/orders/12/invoice").principal(BOB))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"INV-000012.pdf\""))
                .andExpect(header().string(DocumentResponses.SOURCE_HEADER, "generated"))
                .andReturn();

        byte[] body = result.getResponse().getContentAsByteArray();
        assertThat(new String(body, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(TestDocuments.text(body)).contains("Рахунок № INV-000012");
    }

    @Test
    void brokenTemplateGives500JsonAndNoPdf() throws Exception {
        when(orderService.getAccessibleOrder(eq(12L), any())).thenReturn(OrderFixtures.orderWithDiscount());

        MvcResult result = mockMvc("test/broken-invoice.ftlh").perform(get("/api/orders/12/invoice").principal(BOB))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.template").value("test/broken-invoice.ftlh"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain("%PDF");
    }

    @Test
    void missingTemplateGives500Json() throws Exception {
        when(orderService.getAccessibleOrder(eq(12L), any())).thenReturn(OrderFixtures.orderWithDiscount());

        mockMvc("documents/no-such-template.ftlh").perform(get("/api/orders/12/invoice").principal(BOB))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Документ не сформовано")));
    }

    @Test
    void reportOverLimitGives422WithHint() throws Exception {
        when(booksReportService.catalogPdf(any())).thenThrow(new ReportTooLargeException(620, 500));

        mockMvc("documents/invoice.ftlh").perform(get("/api/reports/books/pdf").principal(ALICE))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.actualRows").value(620))
                .andExpect(jsonPath("$.maxRows").value(500))
                .andExpect(jsonPath("$.hint").value(org.hamcrest.Matchers.containsString("/api/reports/books/csv")));
    }

    @Test
    void booksReportIsPdf() throws Exception {
        when(booksReportService.catalogPdf(any())).thenReturn(
                PdfDocument.generated("books-report.pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII),
                        Instant.parse("2026-12-07T22:30:00Z")));

        mockMvc("documents/invoice.ftlh").perform(get("/api/reports/books/pdf").principal(ALICE))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }

    @Test
    void csvIsStreamedAsAttachment() throws Exception {
        doAnswer(invocation -> {
            OutputStream out = invocation.getArgument(0);
            out.write("\uFEFFid;title\r\n1;Кобзар\r\n".getBytes(StandardCharsets.UTF_8));
            return 1L;
        }).when(csvExporter).write(any());
        MockMvc mockMvc = mockMvc("documents/invoice.ftlh");

        MvcResult started = mockMvc.perform(get("/api/reports/books/csv").principal(ALICE))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult finished = mockMvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"books-20261208-0030.csv\""))
                .andReturn();
        assertThat(finished.getResponse().getContentType()).startsWith("text/csv");
        assertThat(finished.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("1;Кобзар");
    }

    @Test
    void storedStockReportCarriesSourceAndHashHeaders() throws Exception {
        when(stockDocuments.pdf(eq(5L), any())).thenReturn(new PdfDocument("stock-report-5.pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII), PdfDocument.STORED, "ab".repeat(32),
                Instant.parse("2026-12-07T09:15:00Z")));

        mockMvc("documents/invoice.ftlh").perform(get("/api/reports/stock/5/pdf").principal(ALICE))
                .andExpect(status().isOk())
                .andExpect(header().string(DocumentResponses.SOURCE_HEADER, "stored"))
                .andExpect(header().string(DocumentResponses.SHA256_HEADER, "ab".repeat(32)))
                .andExpect(header().string(DocumentResponses.CREATED_AT_HEADER, "2026-12-07T09:15:00Z"));
    }
}
