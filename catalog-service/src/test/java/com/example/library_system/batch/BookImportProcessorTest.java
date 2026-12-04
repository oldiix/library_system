package com.example.library_system.batch;

import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BookImportProcessorTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneId.of("Europe/Kyiv"));
    private static final String ISBN = "978-966-01-0201-6";

    @Mock
    private BookRepository bookRepository;

    @Mock
    private AuthorRepository authorRepository;

    private BookImportProcessor processor;
    private Author shevchenko;

    @BeforeEach
    void setUp() {
        processor = new BookImportProcessor(bookRepository, authorRepository, CLOCK);
        shevchenko = new Author();
        shevchenko.setId(1L);
        shevchenko.setFirstName("Тарас");
        shevchenko.setLastName("Шевченко");
        when(authorRepository.findFirstByFirstNameAndLastName("Тарас", "Шевченко")).thenReturn(Optional.of(shevchenko));
    }

    @Test
    void newIsbn_createsANewBook() {
        when(bookRepository.findByIsbn(ISBN)).thenReturn(List.of());

        Book book = processor.process(row(" Гайдамаки ", "1841", "2"));

        assertThat(book).isNotNull();
        assertThat(book.getId()).isNull();
        assertThat(book.getIsbn()).isEqualTo(ISBN);
        assertThat(book.getTitle()).isEqualTo("Гайдамаки");
        assertThat(book.getPublicationYear()).isEqualTo(1841);
        assertThat(book.getAvailableCopies()).isEqualTo(2);
        assertThat(book.getAuthor()).isSameAs(shevchenko);
    }

    @Test
    void existingIsbnWithChanges_updatesTheExistingBook() {
        Book existing = existing("Гайдамаки", 1841, 2);
        when(bookRepository.findByIsbn(ISBN)).thenReturn(List.of(existing));

        Book book = processor.process(row("Гайдамаки", "1841", "7"));

        assertThat(book).isSameAs(existing);
        assertThat(book.getId()).isEqualTo(42L);
        assertThat(book.getAvailableCopies()).isEqualTo(7);
    }

    @Test
    void existingIsbnWithoutChanges_isFilteredOut() {
        when(bookRepository.findByIsbn(ISBN)).thenReturn(List.of(existing("Гайдамаки", 1841, 2)));

        assertThat(processor.process(row("Гайдамаки", "1841", "2"))).isNull();
    }

    @Test
    void blankTitle_isInvalidWithLineNumber() {
        InvalidImportRowException exception = assertThrows(InvalidImportRowException.class,
                () -> processor.process(row("  ", "1841", "2")));

        assertThat(exception.getLineNumber()).isEqualTo(4);
        assertThat(exception.getMessage()).startsWith("Рядок 4:").contains("назва книги");
        verify(bookRepository, never()).findByIsbn(anyString());
    }

    @Test
    void textInsteadOfYear_isInvalid() {
        InvalidImportRowException exception = assertThrows(InvalidImportRowException.class,
                () -> processor.process(row("Гайдамаки", "abc", "2")));

        assertThat(exception.getReason()).contains("рік видання").contains("abc");
    }

    @Test
    void yearInTheFuture_isInvalid() {
        assertThrows(InvalidImportRowException.class, () -> processor.process(row("Гайдамаки", "2031", "2")));
    }

    @Test
    void negativeCopies_isInvalid() {
        assertThrows(InvalidImportRowException.class, () -> processor.process(row("Гайдамаки", "1841", "-1")));
    }

    @Test
    void malformedIsbn_isInvalid() {
        BookImportRow row = new BookImportRow(5, "12345", "Гайдамаки", "1841", "2", "Тарас", "Шевченко");

        InvalidImportRowException exception = assertThrows(InvalidImportRowException.class, () -> processor.process(row));

        assertThat(exception.getReason()).contains("ISBN");
    }

    @Test
    void unknownAuthor_isInvalid() {
        BookImportRow row = new BookImportRow(6, ISBN, "Гайдамаки", "1841", "2", "Невідомий", "Автор");

        InvalidImportRowException exception = assertThrows(InvalidImportRowException.class, () -> processor.process(row));

        assertThat(exception.getReason()).contains("немає в каталозі");
    }

    @Test
    void isbnSharedByTwoBooks_isInvalid() {
        when(bookRepository.findByIsbn(ISBN)).thenReturn(List.of(existing("A", 1841, 1), existing("B", 1841, 1)));

        InvalidImportRowException exception = assertThrows(InvalidImportRowException.class,
                () -> processor.process(row("Гайдамаки", "1841", "2")));

        assertThat(exception.getReason()).contains("кільком книгам");
    }

    private static BookImportRow row(String title, String year, String copies) {
        return new BookImportRow(4, ISBN, title, year, copies, "Тарас", "Шевченко");
    }

    private Book existing(String title, int year, int copies) {
        Book book = new Book();
        book.setId(42L);
        book.setIsbn(ISBN);
        book.setTitle(title);
        book.setPublicationYear(year);
        book.setAvailableCopies(copies);
        book.setAuthor(shevchenko);
        return book;
    }
}
