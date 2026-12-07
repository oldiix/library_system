package com.example.library_system.document;

import com.example.library_system.entity.Book;
import com.example.library_system.repository.BookRepository;
import com.example.library_system.web.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class BooksReportService {

    public static final String TEMPLATE = "documents/books-report.ftlh";

    private static final Logger log = LoggerFactory.getLogger(BooksReportService.class);

    private final BookRepository bookRepository;
    private final PdfRenderer renderer;
    private final DocumentFormats formats;
    private final ReportProperties properties;
    private final Clock clock;

    public BooksReportService(BookRepository bookRepository, PdfRenderer renderer, DocumentFormats formats,
                              ReportProperties properties, Clock clock) {
        this.bookRepository = bookRepository;
        this.renderer = renderer;
        this.formats = formats;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PdfDocument catalogPdf(AuthenticatedUser user) {
        int limit = properties.maxRows();
        List<Book> books = bookRepository.findForReport(PageRequest.of(0, limit + 1));
        if (books.size() > limit) {
            long actual = bookRepository.count();
            log.warn("Books report refused for {}: {} rows, limit {}", user.username(), actual, limit);
            throw new ReportTooLargeException(actual, limit);
        }
        Instant now = clock.instant();
        List<BooksReportRow> rows = new ArrayList<>();
        int totalCopies = 0;
        for (Book book : books) {
            rows.add(new BooksReportRow(rows.size() + 1, book.getTitle(),
                    book.getAuthor().getFirstName() + " " + book.getAuthor().getLastName(),
                    formats.text(book.getIsbn()),
                    book.getPublicationYear() == null ? DocumentFormats.EMPTY : String.valueOf(book.getPublicationYear()),
                    book.getAvailableCopies(), formats.money(book.getPrice())));
            totalCopies += book.getAvailableCopies();
        }
        BooksReportView view = new BooksReportView(properties.issuer(), formats.dateTime(now), user.username(),
                formats.zoneName(), rows.size(), totalCopies, limit, rows);
        byte[] pdf = renderer.render(TEMPLATE, view);
        log.info("Books report with {} rows generated for {} ({} bytes)", rows.size(), user.username(), pdf.length);
        return PdfDocument.generated("books-report.pdf", pdf, now);
    }
}
