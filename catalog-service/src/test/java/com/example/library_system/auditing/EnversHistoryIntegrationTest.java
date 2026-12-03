package com.example.library_system.auditing;

import com.example.library_system.config.JpaAuditingConfig;
import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.entity.LibraryRevision;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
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

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({JpaAuditingConfig.class, SecurityAuditorAware.class, EnversHistoryIntegrationTest.FixedClockConfig.class})
class EnversHistoryIntegrationTest {

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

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
    void everyVersionIsStoredWithTypeAuthorAndTime() {
        loginAs("alice");
        Book book = bookRepository.saveAndFlush(book("Лісова пісня", 2));
        createdBooks.add(book.getId());

        loginAs("bob");
        book.setTitle("Лісова пісня (нове видання)");
        bookRepository.saveAndFlush(book);

        loginAs("alice");
        bookRepository.delete(book);

        List<Object[]> history = history(book.getId());

        assertThat(history).hasSize(3);
        assertThat(history).extracting(row -> row[2])
                .containsExactly(RevisionType.ADD, RevisionType.MOD, RevisionType.DEL);
        assertThat(history).extracting(row -> ((LibraryRevision) row[1]).getUsername())
                .containsExactly("alice", "bob", "alice");
        assertThat(history).extracting(row -> ((Book) row[0]).getTitle())
                .containsExactly("Лісова пісня", "Лісова пісня (нове видання)", "Лісова пісня (нове видання)");
        assertThat(history).allSatisfy(row -> assertThat(((LibraryRevision) row[1]).getTimestamp()).isPositive());
    }

    @Test
    void changeOfAvailableCopiesOnly_doesNotCreateANewVersion() {
        loginAs("alice");
        Book book = bookRepository.saveAndFlush(book("Заповіт", 5));
        createdBooks.add(book.getId());

        book.setAvailableCopies(4);
        bookRepository.saveAndFlush(book);
        book.setAvailableCopies(3);
        bookRepository.saveAndFlush(book);

        assertThat(history(book.getId())).hasSize(1);
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getAvailableCopies()).isEqualTo(3);
    }

    @Test
    void availableCopiesIsNotStoredInHistory() {
        loginAs("alice");
        Book book = bookRepository.saveAndFlush(book("Кобзар", 7));
        createdBooks.add(book.getId());

        Book firstVersion = (Book) history(book.getId()).get(0)[0];

        assertThat(firstVersion.getTitle()).isEqualTo("Кобзар");
        assertThat(firstVersion.getAvailableCopies()).isNull();
    }

    @Test
    void changeWithoutUser_isARevisionOfSystem() {
        SecurityContextHolder.clearContext();
        Author author = authorRepository.saveAndFlush(author("Григорій", "Сковорода"));
        createdAuthors.add(author.getId());

        try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {
            AuditReader reader = AuditReaderFactory.get(entityManager);
            Number revision = reader.getRevisions(Author.class, author.getId()).get(0);
            LibraryRevision info = reader.findRevision(LibraryRevision.class, revision);

            assertThat(info.getUsername()).isEqualTo(SecurityAuditorAware.SYSTEM);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> history(Long bookId) {
        try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {
            return AuditReaderFactory.get(entityManager).createQuery()
                    .forRevisionsOfEntity(Book.class, false, true)
                    .add(AuditEntity.id().eq(bookId))
                    .addOrder(AuditEntity.revisionNumber().asc())
                    .getResultList();
        }
    }

    private Book book(String title, int copies) {
        Author author = authorRepository.saveAndFlush(author("Леся", "Українка"));
        createdAuthors.add(author.getId());
        Book book = new Book();
        book.setTitle(title);
        book.setIsbn("978-966-01-0002-8");
        book.setPublicationYear(1911);
        book.setAvailableCopies(copies);
        book.setAuthor(author);
        return book;
    }

    private static Author author(String firstName, String lastName) {
        Author author = new Author();
        author.setFirstName(firstName);
        author.setLastName(lastName);
        author.setCountry("Україна");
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
