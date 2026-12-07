package com.example.library_system.document;

import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.repository.BookRepository;
import com.example.library_system.web.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BooksReportServiceTest {

    private static final AuthenticatedUser ALICE = new AuthenticatedUser("alice", List.of("ADMIN"));

    private final BookRepository bookRepository = mock(BookRepository.class);

    private BooksReportService service(int maxRows) {
        return new BooksReportService(bookRepository, TestDocuments.renderer(), TestDocuments.formats(),
                TestDocuments.properties(maxRows, "documents/invoice.ftlh"), TestDocuments.CLOCK);
    }

    @Test
    void longReportHasPageNumbersAndTableHeaderOnEveryPage() throws IOException {
        when(bookRepository.findForReport(any(Pageable.class))).thenReturn(books(90));

        PdfDocument document = service(500).catalogPdf(ALICE);

        int pages = TestDocuments.pages(document.content());
        assertThat(pages).isGreaterThanOrEqualTo(2);
        for (int page = 1; page <= pages; page++) {
            String text = TestDocuments.pageText(document.content(), page);
            assertThat(text).contains("Назва Автор ISBN");
            assertThat(text).contains("Сторінка " + page + " з " + pages);
            assertThat(text).contains("Каталог книг · 08.12.2026 00:30");
        }
        String all = TestDocuments.text(document.content());
        assertThat(all).contains("Книг у звіті 90 (ліміт PDF — 500)");
        assertThat(all).contains("Книга 090");
        assertThat(all).contains("250,00");
    }

    @Test
    void reportOverLimitIsRefusedWithCount() {
        when(bookRepository.findForReport(any(Pageable.class))).thenReturn(books(11));
        when(bookRepository.count()).thenReturn(240L);

        ReportTooLargeException error = assertThrows(ReportTooLargeException.class,
                () -> service(10).catalogPdf(ALICE));

        assertThat(error.getActualRows()).isEqualTo(240);
        assertThat(error.getMaxRows()).isEqualTo(10);
        assertThat(error.getMessage()).contains("240").contains("10");
    }

    @Test
    void reportExactlyAtLimitIsAllowed() throws IOException {
        when(bookRepository.findForReport(any(Pageable.class))).thenReturn(books(10));

        PdfDocument document = service(10).catalogPdf(ALICE);

        assertThat(TestDocuments.text(document.content())).contains("Книг у звіті 10 (ліміт PDF — 10)");
    }

    private static List<Book> books(int count) {
        Author author = new Author();
        author.setFirstName("Тарас");
        author.setLastName("Шевченко");
        List<Book> books = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Book book = new Book();
            book.setTitle(String.format("Книга %03d", i));
            book.setIsbn(i % 7 == 0 ? null : "978-966-77-" + String.format("%04d", i) + "-1");
            book.setPublicationYear(i % 5 == 0 ? null : 1900 + i);
            book.setAvailableCopies(i % 9);
            book.setPrice(i % 4 == 0 ? null : new BigDecimal("250.00"));
            book.setAuthor(author);
            books.add(book);
        }
        return books;
    }
}
