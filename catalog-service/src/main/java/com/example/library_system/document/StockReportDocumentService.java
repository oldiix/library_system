package com.example.library_system.document;

import com.example.library_system.entity.StockReport;
import com.example.library_system.repository.StockReportRepository;
import com.example.library_system.web.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
public class StockReportDocumentService {

    public static final String DOCUMENT_TYPE = "STOCK_REPORT";
    public static final String TEMPLATE = "documents/stock-report.ftlh";

    private static final Logger log = LoggerFactory.getLogger(StockReportDocumentService.class);

    private final StockReportRepository stockReportRepository;
    private final GeneratedDocumentStore store;
    private final PdfRenderer renderer;
    private final DocumentFormats formats;
    private final ReportProperties properties;
    private final Clock clock;

    public StockReportDocumentService(StockReportRepository stockReportRepository, GeneratedDocumentStore store,
                                      PdfRenderer renderer, DocumentFormats formats, ReportProperties properties,
                                      Clock clock) {
        this.stockReportRepository = stockReportRepository;
        this.store = store;
        this.renderer = renderer;
        this.formats = formats;
        this.properties = properties;
        this.clock = clock;
    }

    public PdfDocument pdf(Long reportId, AuthenticatedUser user) {
        StockReport report = stockReportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Звіт про залишки з id " + reportId + " не знайдено"));
        String version = report.getGeneratedAt().truncatedTo(ChronoUnit.SECONDS).toString();
        Optional<StoredDocument> stored = store.find(DOCUMENT_TYPE, reportId, version);
        if (stored.isPresent()) {
            log.info("Stock report {} (version {}) returned from storage to {}, sha256 {}",
                    reportId, version, user.username(), stored.get().sha256());
            return toPdf(stored.get());
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        byte[] pdf = renderer.render(TEMPLATE, view(report, now, user));
        StoredDocument document = new StoredDocument(DOCUMENT_TYPE, reportId, version,
                "stock-report-" + reportId + ".pdf", pdf, Sha256.hex(pdf), now, user.username());
        try {
            store.insert(document);
        } catch (DuplicateKeyException e) {
            log.info("Stock report {} was stored by a parallel request, returning that copy", reportId);
            return store.find(DOCUMENT_TYPE, reportId, version).map(StockReportDocumentService::toPdf)
                    .orElseThrow(() -> e);
        }
        log.info("Stock report {} (version {}) generated and stored for {}, sha256 {}",
                reportId, version, user.username(), document.sha256());
        return new PdfDocument(document.fileName(), pdf, PdfDocument.GENERATED, document.sha256(), now);
    }

    private StockReportView view(StockReport report, Instant now, AuthenticatedUser user) {
        return new StockReportView(
                String.format("SR-%06d", report.getId()),
                properties.issuer(),
                report.getReportName(),
                formats.date(report.getReportDate()),
                report.getThreshold(),
                report.getBooksCount(),
                titles(report.getBookTitles()),
                formats.dateTime(report.getGeneratedAt()),
                formats.dateTime(now),
                user.username(),
                formats.zoneName());
    }

    static List<String> titles(String bookTitles) {
        if (bookTitles == null || bookTitles.isBlank()) {
            return List.of();
        }
        return Arrays.stream(bookTitles.split(";")).map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    private static PdfDocument toPdf(StoredDocument stored) {
        return new PdfDocument(stored.fileName(), stored.content(), PdfDocument.STORED, stored.sha256(),
                stored.createdAt());
    }
}
