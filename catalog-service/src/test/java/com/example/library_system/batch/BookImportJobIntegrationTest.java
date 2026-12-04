package com.example.library_system.batch;

import com.example.library_system.entity.Book;
import com.example.library_system.repository.BookRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.test.JobLauncherTestUtils;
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
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@SpringBatchTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@ImportAutoConfiguration(BatchAutoConfiguration.class)
@Import({BookImportJobConfig.class, BookImportProcessor.class, BookImportStepListener.class,
        BookImportJobIntegrationTest.TestConfig.class})
@TestPropertySource(properties = {
        "library.import.directory=src/test/resources/imports",
        "library.import.chunk-size=2",
        "spring.batch.job.enabled=false"
})
@SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
class BookImportJobIntegrationTest {

    private static final String FILE = "books-import-test.csv";

    @Autowired
    private JobLauncherTestUtils jobLauncherTestUtils;

    @Autowired
    private JobRepositoryTestUtils jobRepositoryTestUtils;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanUp() {
        jobRepositoryTestUtils.removeJobExecutions();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM books WHERE isbn LIKE '978-966-01-03%'");
        jdbc.update("UPDATE books SET available_copies = 3 WHERE isbn = '978-966-01-0002-8'");
        jdbc.update("DELETE FROM books_aud");
        jdbc.update("DELETE FROM revinfo");
    }

    @Test
    void importCreatesNewBooksUpdatesChangedOnesAndFiltersUnchanged() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchJob(parameters(1));

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        StepExecution step = execution.getStepExecutions().iterator().next();
        assertThat(step.getReadCount()).isEqualTo(5);
        assertThat(step.getWriteCount()).isEqualTo(4);
        assertThat(step.getFilterCount()).isEqualTo(1);
        assertThat(step.getSkipCount()).isZero();
        assertThat(step.getCommitCount()).isEqualTo(3);

        assertThat(bookRepository.findByIsbn("978-966-01-0002-8")).singleElement()
                .extracting(Book::getAvailableCopies).isEqualTo(4);
        List<Book> created = bookRepository.findByIsbn("978-966-01-0301-5");
        assertThat(created).singleElement().satisfies(book -> {
            assertThat(book.getTitle()).isEqualTo("Гайдамаки");
            assertThat(book.getAuthor().getLastName()).isEqualTo("Шевченко");
        });
    }

    @Test
    void secondImportOfTheSameContent_createsNoDuplicates() throws Exception {
        jobLauncherTestUtils.launchJob(parameters(1));
        long booksAfterFirstImport = bookRepository.count();

        JobExecution second = jobLauncherTestUtils.launchJob(parameters(2));

        StepExecution step = second.getStepExecutions().iterator().next();
        assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(step.getReadCount()).isEqualTo(5);
        assertThat(step.getFilterCount()).isEqualTo(5);
        assertThat(step.getWriteCount()).isZero();
        assertThat(bookRepository.count()).isEqualTo(booksAfterFirstImport);
    }

    @Test
    void missingFile_failsTheJob() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addString(BookImportJobConfig.FILE_NAME, "no-such-file.csv")
                .toJobParameters());

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
    }

    private static JobParameters parameters(long attempt) {
        return new JobParametersBuilder()
                .addString(BookImportJobConfig.FILE_NAME, FILE)
                .addLong("attempt", attempt)
                .toJobParameters();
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
