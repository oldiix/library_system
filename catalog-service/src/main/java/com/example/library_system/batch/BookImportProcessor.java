package com.example.library_system.batch;

import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Year;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookImportProcessor implements ItemProcessor<BookImportRow, Book> {

    private static final Pattern ISBN = Pattern.compile("\\d{3}-\\d{1,5}-\\d{1,7}-\\d{1,7}-[\\dX]");
    private static final int FIRST_PRINTED_BOOK_YEAR = 1450;
    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_COPIES = 10_000;

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final Clock clock;

    @Override
    public Book process(BookImportRow row) {
        String isbn = required(row, row.isbn(), "ISBN");
        if (!ISBN.matcher(isbn).matches()) {
            throw invalid(row, "ISBN '" + isbn + "' має неправильний формат");
        }
        String title = required(row, row.title(), "назва книги");
        if (title.length() > MAX_TITLE_LENGTH) {
            throw invalid(row, "назва довша за " + MAX_TITLE_LENGTH + " символів");
        }
        int year = number(row, row.publicationYear(), "рік видання");
        int currentYear = Year.now(clock).getValue();
        if (year < FIRST_PRINTED_BOOK_YEAR || year > currentYear) {
            throw invalid(row, "рік видання " + year + " поза межами " + FIRST_PRINTED_BOOK_YEAR + "–" + currentYear);
        }
        int copies = number(row, row.availableCopies(), "кількість примірників");
        if (copies < 0 || copies > MAX_COPIES) {
            throw invalid(row, "кількість примірників " + copies + " поза межами 0–" + MAX_COPIES);
        }
        String firstName = required(row, row.authorFirstName(), "ім'я автора");
        String lastName = required(row, row.authorLastName(), "прізвище автора");
        Author author = authorRepository.findFirstByFirstNameAndLastName(firstName, lastName)
                .orElseThrow(() -> invalid(row, "автора '" + firstName + " " + lastName + "' немає в каталозі"));

        List<Book> sameIsbn = bookRepository.findByIsbn(isbn);
        if (sameIsbn.size() > 1) {
            throw invalid(row, "ISBN " + isbn + " належить кільком книгам у каталозі");
        }
        if (sameIsbn.isEmpty()) {
            Book book = new Book();
            book.setIsbn(isbn);
            apply(book, title, year, copies, author);
            log.debug("Рядок {}: нова книга {} «{}»", row.lineNumber(), isbn, title);
            return book;
        }
        Book existing = sameIsbn.get(0);
        if (unchanged(existing, title, year, copies, author)) {
            log.debug("Рядок {}: книга {} не змінилась, рядок відфільтровано", row.lineNumber(), isbn);
            return null;
        }
        apply(existing, title, year, copies, author);
        log.debug("Рядок {}: книгу {} оновлено", row.lineNumber(), isbn);
        return existing;
    }

    private static boolean unchanged(Book book, String title, int year, int copies, Author author) {
        return Objects.equals(book.getTitle(), title)
                && Objects.equals(book.getPublicationYear(), year)
                && Objects.equals(book.getAvailableCopies(), copies)
                && book.getAuthor() != null
                && Objects.equals(book.getAuthor().getId(), author.getId());
    }

    private static void apply(Book book, String title, int year, int copies, Author author) {
        book.setTitle(title);
        book.setPublicationYear(year);
        book.setAvailableCopies(copies);
        book.setAuthor(author);
    }

    private static String required(BookImportRow row, String value, String field) {
        if (value == null || value.isBlank()) {
            throw invalid(row, "не заповнено поле «" + field + "»");
        }
        return value.strip();
    }

    private static int number(BookImportRow row, String value, String field) {
        String text = required(row, value, field);
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException exception) {
            throw invalid(row, "поле «" + field + "» має бути цілим числом, а не '" + text + "'");
        }
    }

    private static InvalidImportRowException invalid(BookImportRow row, String reason) {
        return new InvalidImportRowException(row.lineNumber(), reason);
    }
}
