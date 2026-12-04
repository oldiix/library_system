package com.example.library_system.batch;

import com.example.library_system.dto.ImportStartedResponse;
import com.example.library_system.dto.ImportStatusResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.JobParametersInvalidException;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;

@Slf4j
@Service
public class BookImportService {

    public static final String FILE_HASH = "fileHash";
    public static final String FORCED_AT = "forcedAt";
    public static final String LAUNCHED_BY = "launchedBy";
    private static final int MAX_EXIT_MESSAGE = 500;

    private final Job bookImportJob;
    private final JobRepository jobRepository;
    private final JobExplorer jobExplorer;
    private final ImportFileResolver importFileResolver;
    private final Clock clock;
    private final TaskExecutorJobLauncher asyncLauncher;

    public BookImportService(Job bookImportJob, JobRepository jobRepository, JobExplorer jobExplorer,
                             ImportFileResolver importFileResolver, Clock clock) throws Exception {
        this.bookImportJob = bookImportJob;
        this.jobRepository = jobRepository;
        this.jobExplorer = jobExplorer;
        this.importFileResolver = importFileResolver;
        this.clock = clock;
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("book-import-");
        executor.setConcurrencyLimit(2);
        this.asyncLauncher = new TaskExecutorJobLauncher();
        this.asyncLauncher.setJobRepository(jobRepository);
        this.asyncLauncher.setTaskExecutor(executor);
        this.asyncLauncher.afterPropertiesSet();
    }

    public ImportStartedResponse start(String fileName, boolean force, String launchedBy) {
        Path file = importFileResolver.resolve(fileName);
        JobParametersBuilder builder = new JobParametersBuilder()
                .addString(BookImportJobConfig.FILE_NAME, fileName)
                .addString(FILE_HASH, sha256(file))
                .addString(LAUNCHED_BY, launchedBy, false);
        if (force) {
            builder.addLong(FORCED_AT, clock.millis());
        }
        JobParameters parameters = builder.toJobParameters();
        try {
            JobExecution execution = asyncLauncher.run(bookImportJob, parameters);
            log.info("Book import #{} of '{}' accepted (force={}, launched by {})",
                    execution.getId(), fileName, force, launchedBy);
            return new ImportStartedResponse(execution.getId(), fileName, execution.getStatus().name(), force,
                    "/api/imports/" + execution.getId());
        } catch (JobInstanceAlreadyCompleteException alreadyDone) {
            JobExecution previous = jobRepository.getLastJobExecution(BookImportJobConfig.JOB_NAME, parameters);
            Long previousId = previous == null ? null : previous.getId();
            log.warn("Book import of '{}' rejected: the same file was already imported in #{}", fileName, previousId);
            throw new ImportAlreadyCompletedException(fileName, previousId);
        } catch (JobExecutionAlreadyRunningException running) {
            throw new ImportAlreadyRunningException(fileName);
        } catch (JobRestartException | JobParametersInvalidException exception) {
            throw new IllegalStateException("Не вдалося запустити імпорт файлу '" + fileName + "'", exception);
        }
    }

    public ImportStatusResponse status(Long executionId) {
        JobExecution execution = jobExplorer.getJobExecution(executionId);
        if (execution == null || !BookImportJobConfig.JOB_NAME.equals(execution.getJobInstance().getJobName())) {
            throw new ImportExecutionNotFoundException(executionId);
        }
        StepExecution step = execution.getStepExecutions().stream().findFirst().orElse(null);
        JobParameters parameters = execution.getJobParameters();
        return new ImportStatusResponse(
                execution.getId(),
                parameters.getString(BookImportJobConfig.FILE_NAME),
                execution.getStatus().name(),
                execution.getExitStatus().getExitCode(),
                shorten(step != null && !step.getExitStatus().getExitDescription().isBlank()
                        ? step.getExitStatus().getExitDescription()
                        : execution.getExitStatus().getExitDescription()),
                parameters.getString(LAUNCHED_BY),
                execution.getStartTime(),
                execution.getEndTime(),
                step == null ? 0 : step.getReadCount(),
                step == null ? 0 : step.getWriteCount(),
                step == null ? 0 : step.getFilterCount(),
                step == null ? 0 : step.getSkipCount(),
                step == null ? 0 : step.getReadSkipCount(),
                step == null ? 0 : step.getProcessSkipCount(),
                step == null ? 0 : step.getCommitCount(),
                step == null ? 0 : step.getRollbackCount());
    }

    static String sha256(Path file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new DigestInputStream(Files.newInputStream(file), digest)) {
                input.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String shorten(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String firstLine = text.lines().findFirst().orElse(text);
        return firstLine.length() > MAX_EXIT_MESSAGE ? firstLine.substring(0, MAX_EXIT_MESSAGE) : firstLine;
    }
}
