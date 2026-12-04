package com.example.library_system.batch;

import com.example.library_system.auditing.SecurityAuditorAware;
import com.example.library_system.config.JpaAuditingConfig;
import com.example.library_system.dto.ImportStartedResponse;
import com.example.library_system.dto.ImportStatusResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.test.JobRepositoryTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.batch.BatchAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@SpringBatchTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@ImportAutoConfiguration(BatchAutoConfiguration.class)
@Import({BookImportService.class, BookImportJobConfig.class, BookImportProcessor.class, BookImportStepListener.class,
        ImportIdentityListener.class, BookImportSkipListener.class, ImportFileResolver.class,
        JpaAuditingConfig.class, SecurityAuditorAware.class, BookImportServiceIntegrationTest.TestConfig.class})
@TestPropertySource(properties = {
        "library.import.directory=src/test/resources/imports",
        "library.import.chunk-size=2",
        "library.import.skip-limit=5",
        "spring.batch.job.enabled=false"
})
@SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
class BookImportServiceIntegrationTest {

    private static final String FILE = "books-import-test.csv";

    @Autowired
    private BookImportService bookImportService;

    @Autowired
    private JobRepositoryTestUtils jobRepositoryTestUtils;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanUp() {
        jobRepositoryTestUtils.removeJobExecutions();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM books WHERE isbn LIKE '978-966-01-03%' OR isbn LIKE '978-966-01-02%'");
        jdbc.update("UPDATE books SET available_copies = 3 WHERE isbn = '978-966-01-0002-8'");
        jdbc.update("DELETE FROM books_aud");
        jdbc.update("DELETE FROM revinfo");
    }

    @Test
    void startReturnsImmediatelyAndStatusShowsCountersWhenFinished() {
        ImportStartedResponse started = bookImportService.start(FILE, false, "alice");

        assertThat(started.executionId()).isNotNull();
        assertThat(started.statusUrl()).isEqualTo("/api/imports/" + started.executionId());

        ImportStatusResponse status = awaitFinished(started.executionId());
        assertThat(status.status()).isEqualTo("COMPLETED");
        assertThat(status.fileName()).isEqualTo(FILE);
        assertThat(status.launchedBy()).isEqualTo("alice");
        assertThat(status.readCount()).isEqualTo(5);
        assertThat(status.writeCount()).isEqualTo(4);
        assertThat(status.filterCount()).isEqualTo(1);
        assertThat(status.skipCount()).isZero();
        assertThat(status.startTime()).isNotNull();
        assertThat(status.endTime()).isNotNull();
    }

    @Test
    void sameFileAgain_isRejectedWithThePreviousExecution() {
        ImportStartedResponse first = bookImportService.start(FILE, false, "alice");
        awaitFinished(first.executionId());

        ImportAlreadyCompletedException exception = assertThrows(ImportAlreadyCompletedException.class,
                () -> bookImportService.start(FILE, false, "alice"));

        assertThat(exception.getPreviousExecutionId()).isEqualTo(first.executionId());
        assertThat(exception.getMessage()).contains("force=true");
    }

    @Test
    void forcedRepeat_startsANewExecutionThatChangesNothing() {
        ImportStartedResponse first = bookImportService.start(FILE, false, "alice");
        awaitFinished(first.executionId());

        ImportStartedResponse forced = bookImportService.start(FILE, true, "alice");

        assertThat(forced.executionId()).isNotEqualTo(first.executionId());
        assertThat(forced.forced()).isTrue();
        ImportStatusResponse status = awaitFinished(forced.executionId());
        assertThat(status.status()).isEqualTo("COMPLETED");
        assertThat(status.writeCount()).isZero();
        assertThat(status.filterCount()).isEqualTo(5);
    }

    @Test
    void skippedRows_areCountedInTheStatus() {
        ImportStartedResponse started = bookImportService.start("books-with-errors.csv", false, "alice");

        ImportStatusResponse status = awaitFinished(started.executionId());

        assertThat(status.status()).isEqualTo("COMPLETED");
        assertThat(status.writeCount()).isEqualTo(2);
        assertThat(status.skipCount()).isEqualTo(5);
        assertThat(status.readSkipCount()).isEqualTo(1);
        assertThat(status.processSkipCount()).isEqualTo(4);
    }

    @Test
    void failedImport_reportsFailedStatusAndReason() {
        ImportStartedResponse started = bookImportService.start("books-too-many-errors.csv", false, "alice");

        ImportStatusResponse status = awaitFinished(started.executionId());

        assertThat(status.status()).isEqualTo("FAILED");
        assertThat(status.exitMessage()).contains("Skip limit");
    }

    @Test
    void pathTraversal_isRejectedBeforeAnythingStarts() {
        assertThrows(InvalidImportFileException.class,
                () -> bookImportService.start("../../src/main/resources/application.yml", false, "alice"));
        assertThat(new JdbcTemplate(dataSource).queryForObject("SELECT COUNT(*) FROM BATCH_JOB_EXECUTION", Integer.class))
                .isZero();
    }

    @Test
    void unknownExecution_isNotFound() {
        assertThrows(ImportExecutionNotFoundException.class, () -> bookImportService.status(999_999L));
    }

    @Test
    void sameContentGivesSameFingerprint() {
        String first = BookImportService.sha256(java.nio.file.Path.of("src/test/resources/imports", FILE));
        String second = BookImportService.sha256(java.nio.file.Path.of("src/test/resources/imports", FILE));
        String other = BookImportService.sha256(java.nio.file.Path.of("src/test/resources/imports", "books-with-errors.csv"));

        assertThat(first).isEqualTo(second).hasSize(64).isNotEqualTo(other);
    }

    private ImportStatusResponse awaitFinished(Long executionId) {
        return await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(100))
                .until(() -> bookImportService.status(executionId),
                        status -> status.endTime() != null && !"STARTED".equals(status.status())
                                && !"STARTING".equals(status.status()));
    }

    @TestConfiguration
    @EnableConfigurationProperties(BookImportProperties.class)
    static class TestConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneId.of("Europe/Kyiv"));
        }
    }
}
