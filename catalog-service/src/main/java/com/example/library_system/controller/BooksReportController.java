package com.example.library_system.controller;

import com.example.library_system.document.BookCsvExporter;
import com.example.library_system.document.BooksReportService;
import com.example.library_system.web.AuthenticatedUser;
import com.example.library_system.web.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/reports/books")
@RequiredArgsConstructor
public class BooksReportController {

    public static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    private final BooksReportService booksReportService;
    private final BookCsvExporter csvExporter;
    private final Clock clock;

    @GetMapping("/pdf")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> pdf(@CurrentUser AuthenticatedUser user) {
        return DocumentResponses.pdf(booksReportService.catalogPdf(user));
    }

    @GetMapping("/csv")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StreamingResponseBody> csv() {
        String fileName = "books-" + FILE_TIME.format(LocalDateTime.now(clock)) + ".csv";
        StreamingResponseBody body = csvExporter::write;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .contentType(TEXT_CSV)
                .body(body);
    }
}
