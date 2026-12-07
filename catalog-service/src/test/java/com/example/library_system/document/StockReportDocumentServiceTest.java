package com.example.library_system.document;

import com.example.library_system.entity.StockReport;
import com.example.library_system.repository.StockReportRepository;
import com.example.library_system.web.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StockReportDocumentServiceTest {

    private static final AuthenticatedUser ALICE = new AuthenticatedUser("alice", List.of("ADMIN"));

    @Autowired
    private StockReportRepository stockReportRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanUp() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM generated_documents");
        jdbc.update("DELETE FROM stock_reports");
    }

    @Test
    void firstRequestGeneratesAndStoresThenSameFileIsReturnedEvenAfterRestart() throws IOException {
        StockReport report = saveReport(LocalDateTime.of(2026, 12, 7, 8, 0));

        PdfDocument first = service("2026-12-07T09:15:00Z").pdf(report.getId(), ALICE);
        PdfDocument second = service("2026-12-07T09:16:00Z").pdf(report.getId(), ALICE);
        PdfDocument afterRestart = service("2026-12-08T12:00:00Z").pdf(report.getId(), ALICE);

        assertThat(first.source()).isEqualTo(PdfDocument.GENERATED);
        assertThat(second.source()).isEqualTo(PdfDocument.STORED);
        assertThat(afterRestart.source()).isEqualTo(PdfDocument.STORED);
        assertThat(second.content()).isEqualTo(first.content());
        assertThat(afterRestart.content()).isEqualTo(first.content());
        assertThat(afterRestart.sha256()).isEqualTo(first.sha256()).isEqualTo(Sha256.hex(first.content()));
        assertThat(afterRestart.createdAt()).isEqualTo(Instant.parse("2026-12-07T09:15:00Z"));
        assertThat(rows()).isEqualTo(1);
        String text = TestDocuments.text(afterRestart.content());
        assertThat(text).contains("Звіт про залишки");
        assertThat(text).contains("Документ № SR-");
        assertThat(text).contains("Документ видано 07.12.2026 11:15 (Europe/Kyiv) користувачу alice");
        assertThat(text).contains("Гайдамаки").contains("Кобзар");
    }

    @Test
    void regeneratedReportGetsNewDocumentVersion() {
        StockReport report = saveReport(LocalDateTime.of(2026, 12, 7, 8, 0));
        PdfDocument first = service("2026-12-07T09:15:00Z").pdf(report.getId(), ALICE);

        report.setGeneratedAt(LocalDateTime.of(2026, 12, 7, 18, 0));
        report.setBookTitles("Кобзар");
        report.setBooksCount(1);
        stockReportRepository.saveAndFlush(report);
        PdfDocument second = service("2026-12-07T16:05:00Z").pdf(report.getId(), ALICE);

        assertThat(second.source()).isEqualTo(PdfDocument.GENERATED);
        assertThat(second.sha256()).isNotEqualTo(first.sha256());
        assertThat(rows()).isEqualTo(2);
    }

    @Test
    void unknownReportGives404() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service("2026-12-07T09:15:00Z").pdf(987654L, ALICE));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void titlesAreSplitForTheTable() {
        assertThat(StockReportDocumentService.titles("Кобзар; Гайдамаки; … ще 3"))
                .containsExactly("Кобзар", "Гайдамаки", "… ще 3");
        assertThat(StockReportDocumentService.titles(null)).isEmpty();
    }

    private StockReportDocumentService service(String now) {
        Clock clock = Clock.fixed(Instant.parse(now), ZoneId.of("Europe/Kyiv"));
        ReportProperties properties = TestDocuments.properties();
        return new StockReportDocumentService(stockReportRepository,
                new GeneratedDocumentStore(new JdbcTemplate(dataSource)), TestDocuments.renderer(),
                new DocumentFormats(properties), properties, clock);
    }

    private StockReport saveReport(LocalDateTime generatedAt) {
        StockReport report = new StockReport();
        report.setReportName("daily-low-stock");
        report.setReportDate(LocalDate.of(2026, 12, 7));
        report.setThreshold(3);
        report.setBooksCount(2);
        report.setBookTitles("Гайдамаки; Кобзар");
        report.setGeneratedAt(generatedAt);
        return stockReportRepository.saveAndFlush(report);
    }

    private int rows() {
        return new JdbcTemplate(dataSource).queryForObject("SELECT COUNT(*) FROM generated_documents", Integer.class);
    }
}
