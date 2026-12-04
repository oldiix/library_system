package com.example.library_system.batch;

import com.example.library_system.entity.Book;
import com.example.library_system.repository.BookRepository;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.data.RepositoryItemWriter;
import org.springframework.batch.item.data.builder.RepositoryItemWriterBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.batch.item.file.transform.FieldSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

@Configuration
public class BookImportJobConfig {

    public static final String JOB_NAME = "bookImportJob";
    public static final String STEP_NAME = "bookImportStep";
    public static final String FILE_NAME = "fileName";

    @Bean
    public Job bookImportJob(JobRepository jobRepository, Step bookImportStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(bookImportStep)
                .build();
    }

    @Bean
    public Step bookImportStep(JobRepository jobRepository,
                               PlatformTransactionManager transactionManager,
                               BookImportProperties properties,
                               FlatFileItemReader<BookImportRow> bookImportReader,
                               BookImportProcessor bookImportProcessor,
                               RepositoryItemWriter<Book> bookImportWriter,
                               BookImportStepListener bookImportStepListener,
                               ImportIdentityListener importIdentityListener,
                               BookImportSkipListener bookImportSkipListener) {
        return new StepBuilder(STEP_NAME, jobRepository)
                .<BookImportRow, Book>chunk(properties.chunkSize(), transactionManager)
                .reader(bookImportReader)
                .processor(bookImportProcessor)
                .writer(bookImportWriter)
                .listener(importIdentityListener)
                .listener(bookImportStepListener)
                .faultTolerant()
                .skip(InvalidImportRowException.class)
                .skip(FlatFileParseException.class)
                .skipLimit(properties.skipLimit())
                .listener(bookImportSkipListener)
                .build();
    }

    @Bean
    @StepScope
    public FlatFileItemReader<BookImportRow> bookImportReader(BookImportProperties properties,
                                                              @Value("#{jobParameters['fileName']}") String fileName) {
        DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer();
        tokenizer.setNames(BookImportRow.COLUMNS);
        return new FlatFileItemReaderBuilder<BookImportRow>()
                .name("bookImportReader")
                .resource(new FileSystemResource(Path.of(properties.directory()).resolve(fileName)))
                .encoding(StandardCharsets.UTF_8.name())
                .linesToSkip(1)
                .lineMapper((line, lineNumber) -> toRow(tokenizer.tokenize(line), lineNumber))
                .build();
    }

    @Bean
    public RepositoryItemWriter<Book> bookImportWriter(BookRepository bookRepository) {
        return new RepositoryItemWriterBuilder<Book>()
                .repository(bookRepository)
                .build();
    }

    private static BookImportRow toRow(FieldSet fields, int lineNumber) {
        return new BookImportRow(lineNumber,
                fields.readString("isbn"),
                fields.readString("title"),
                fields.readString("publicationYear"),
                fields.readString("availableCopies"),
                fields.readString("authorFirstName"),
                fields.readString("authorLastName"));
    }
}
