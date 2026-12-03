package com.example.library_system.service;

import com.example.library_system.auditing.SecurityAuditorAware;
import com.example.library_system.config.JpaAuditingConfig;
import com.example.library_system.dto.AuthorVersionResponse;
import com.example.library_system.dto.BookVersionResponse;
import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({HistoryService.class, JpaAuditingConfig.class, SecurityAuditorAware.class,
        HistoryServiceIntegrationTest.FixedClockConfig.class})
class HistoryServiceIntegrationTest {

    @Autowired
    private HistoryService historyService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private DataSource dataSource;

    private final List<Long> createdBooks = new ArrayList<>();
    private final List<Long> createdAuthors = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        createdBooks.forEach(id -> jdbc.update("DELETE FROM books WHERE id = ?", id));
        createdAuthors.forEach(id -> jdbc.update("DELETE FROM authors WHERE id = ?", id));
        jdbc.update("DELETE FROM books_aud");
        jdbc.update("DELETE FROM authors_aud");
        jdbc.update("DELETE FROM revinfo");
    }

    @Test
    void bookHistory_listsEveryVersionWithAuthorAndChangedFields() {
        loginAs("alice");
        Author author = saveAuthor("Леся", "Українка");
        Book book = new Book();
        book.setTitle("Лісова пісня");
        book.setIsbn("978-966-01-0002-8");
        book.setPublicationYear(1911);
        book.setAvailableCopies(3);
        book.setAuthor(author);
        book = bookRepository.saveAndFlush(book);
        createdBooks.add(book.getId());

        loginAs("bob");
        book.setTitle("Лісова пісня (нове видання)");
        book.setAvailableCopies(1);
        book = bookRepository.saveAndFlush(book);

        loginAs("alice");
        bookRepository.delete(book);

        List<BookVersionResponse> history = historyService.bookHistory(book.getId());

        assertThat(history).extracting(BookVersionResponse::change)
                .containsExactly("CREATED", "UPDATED", "DELETED");
        assertThat(history).extracting(BookVersionResponse::changedBy)
                .containsExactly("alice", "bob", "alice");
        assertThat(history.get(0).changedFields())
                .containsExactly("title", "isbn", "publicationYear", "authorId");
        assertThat(history.get(1).changedFields()).containsExactly("title");
        assertThat(history.get(1).title()).isEqualTo("Лісова пісня (нове видання)");
        assertThat(history.get(2).changedFields()).isEmpty();
        assertThat(history.get(0).authorId()).isEqualTo(author.getId());
        assertThat(history).allSatisfy(version -> assertThat(version.changedAt()).isNotNull());
    }

    @Test
    void authorHistory_listsVersionsOfTheAuthor() {
        loginAs("alice");
        Author author = saveAuthor("Іван", "Франко");
        author.setCountry("Австро-Угорщина");
        authorRepository.saveAndFlush(author);

        List<AuthorVersionResponse> history = historyService.authorHistory(author.getId());

        assertThat(history).extracting(AuthorVersionResponse::change).containsExactly("CREATED", "UPDATED");
        assertThat(history.get(1).changedFields()).containsExactly("country");
        assertThat(history.get(1).country()).isEqualTo("Австро-Угорщина");
    }

    @Test
    void bookCreatedBeforeAuditing_hasEmptyHistory() {
        Long existingId = bookRepository.findAll().get(0).getId();

        assertThat(historyService.bookHistory(existingId)).isEmpty();
    }

    @Test
    void unknownBook_isNotFound() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> historyService.bookHistory(999_999L));

        assertThat(exception.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void unknownAuthor_isNotFound() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> historyService.authorHistory(999_999L));

        assertThat(exception.getStatusCode().value()).isEqualTo(404);
    }

    private Author saveAuthor(String firstName, String lastName) {
        Author author = new Author();
        author.setFirstName(firstName);
        author.setLastName(lastName);
        author.setCountry("Україна");
        author = authorRepository.saveAndFlush(author);
        createdAuthors.add(author.getId());
        return author;
    }

    private static void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(user, null, "ROLE_ADMIN"));
    }

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneId.of("Europe/Kyiv"));
        }
    }
}
