package com.example.library_system.idempotency;

import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class IdempotencyCleanupJobTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneId.of("Europe/Kyiv"));

    private final IdempotencyStore store = mock(IdempotencyStore.class);
    private final LockProvider lockProvider = mock(LockProvider.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(LockConfig.class, IdempotencyCleanupJob.class)
            .withBean(IdempotencyStore.class, () -> store)
            .withBean(LockProvider.class, () -> lockProvider)
            .withBean(Clock.class, () -> CLOCK)
            .withPropertyValues(
                    "server.port=8081",
                    "library.scheduling.time-zone-id=Europe/Kyiv",
                    "library.idempotency.retention=24h",
                    "library.idempotency.cleanup.cron=0 0 0 1 1 *",
                    "library.idempotency.cleanup.lock-at-most-for=50s",
                    "library.idempotency.cleanup.lock-at-least-for=20s");

    @AfterEach
    void resetLockAssert() {
        LockAssert.TestHelper.makeAllAssertsPass(false);
    }

    @Test
    void removesKeysOlderThanRetention(CapturedOutput output) {
        LockAssert.TestHelper.makeAllAssertsPass(true);
        when(store.removeCreatedBefore(LocalDateTime.of(2026, 12, 2, 12, 0))).thenReturn(3);
        IdempotencyCleanupJob job = new IdempotencyCleanupJob(store, CLOCK, new IdempotencyProperties(Duration.ofHours(24)), "8081");

        job.removeExpiredKeys();

        verify(store).removeCreatedBefore(LocalDateTime.of(2026, 12, 2, 12, 0));
        assertThat(output).contains("Idempotency cleanup on catalog:8081: removed 3 key(s)");
    }

    @Test
    void lockTakenByAnotherInstance_jobBodyIsSkipped() {
        when(lockProvider.lock(any())).thenReturn(Optional.empty());

        contextRunner.run(context -> {
            context.getBean(IdempotencyCleanupJob.class).removeExpiredKeys();

            verifyNoInteractions(store);
        });
    }

    @Test
    void lockAcquired_jobRunsAndLockIsReleased() {
        SimpleLock lock = mock(SimpleLock.class);
        when(lockProvider.lock(any())).thenReturn(Optional.of(lock));

        contextRunner.run(context -> {
            context.getBean(IdempotencyCleanupJob.class).removeExpiredKeys();

            verify(store).removeCreatedBefore(LocalDateTime.of(2026, 12, 2, 12, 0));
            verify(lock).unlock();
        });
    }

    @Test
    void lockUsesNameAndDurationsFromConfiguration() {
        when(lockProvider.lock(any())).thenReturn(Optional.empty());

        contextRunner.run(context -> {
            context.getBean(IdempotencyCleanupJob.class).removeExpiredKeys();

            ArgumentCaptor<LockConfiguration> captor = ArgumentCaptor.forClass(LockConfiguration.class);
            verify(lockProvider).lock(captor.capture());
            LockConfiguration configuration = captor.getValue();
            assertThat(configuration.getName()).isEqualTo(IdempotencyCleanupJob.LOCK_NAME);
            assertThat(configuration.getLockAtMostFor()).isEqualTo(Duration.ofSeconds(50));
            assertThat(configuration.getLockAtLeastFor()).isEqualTo(Duration.ofSeconds(20));
        });
    }

    @Configuration
    @EnableSchedulerLock(defaultLockAtMostFor = "PT1M")
    @EnableConfigurationProperties(IdempotencyProperties.class)
    static class LockConfig {
    }
}
