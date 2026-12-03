package com.example.library_system.auditing;

import com.example.library_system.config.JpaAuditingConfig;
import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.entity.StockReport;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import com.example.library_system.repository.StockReportRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({JpaAuditingConfig.class, SecurityAuditorAware.class, AuditFieldsIntegrationTest.FixedClockConfig.class})
class AuditFieldsIntegrationTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 12, 0);

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private StockReportRepository stockReportRepository;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createdEntity_getsCreatorAndTimeFromSecurityContextAndClock() {
        loginAs("alice");

        Author author = authorRepository.saveAndFlush(author("Леся", "Українка"));

        assertThat(author.getCreatedBy()).isEqualTo("alice");
        assertThat(author.getCreatedAt()).isEqualTo(NOW);
        assertThat(author.getUpdatedBy()).isEqualTo("alice");
        assertThat(author.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void updatedEntity_keepsCreatorAndRecordsTheLastEditor() {
        loginAs("alice");
        Book book = new Book();
        book.setTitle("Лісова пісня");
        book.setIsbn("978-966-01-0002-8");
        book.setPublicationYear(1911);
        book.setAvailableCopies(2);
        book.setAuthor(authorRepository.saveAndFlush(author("Леся", "Українка")));
        book = bookRepository.saveAndFlush(book);

        loginAs("bob");
        book.setTitle("Лісова пісня (нове видання)");
        book = bookRepository.saveAndFlush(book);

        assertThat(book.getCreatedBy()).isEqualTo("alice");
        assertThat(book.getUpdatedBy()).isEqualTo("bob");
    }

    @Test
    void changeWithoutUser_isAuditedAsSystem() {
        SecurityContextHolder.clearContext();
        StockReport report = new StockReport();
        report.setReportName("daily");
        report.setReportDate(LocalDate.of(2026, 12, 4));
        report.setThreshold(1);
        report.setBooksCount(0);
        report.setGeneratedAt(NOW);

        StockReport saved = stockReportRepository.saveAndFlush(report);

        assertThat(saved.getCreatedBy()).isEqualTo(SecurityAuditorAware.SYSTEM);
        assertThat(saved.getUpdatedBy()).isEqualTo(SecurityAuditorAware.SYSTEM);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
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
