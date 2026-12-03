package com.example.library_system.idempotency;

import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Component
public class IdempotencyCleanupJob {

    public static final String LOCK_NAME = "idempotency-keys-cleanup";

    private final IdempotencyStore store;
    private final Clock clock;
    private final Duration retention;
    private final String instance;

    public IdempotencyCleanupJob(IdempotencyStore store,
                                 Clock clock,
                                 IdempotencyProperties properties,
                                 @Value("${server.port:8081}") String port) {
        this.store = store;
        this.clock = clock;
        this.retention = properties.retention();
        this.instance = "catalog:" + port;
    }

    @Scheduled(cron = "${library.idempotency.cleanup.cron}", zone = "${library.scheduling.time-zone-id}")
    @SchedulerLock(name = LOCK_NAME,
            lockAtMostFor = "${library.idempotency.cleanup.lock-at-most-for}",
            lockAtLeastFor = "${library.idempotency.cleanup.lock-at-least-for}")
    public void removeExpiredKeys() {
        LockAssert.assertLocked();
        LocalDateTime threshold = LocalDateTime.now(clock).minus(retention);
        int removed = store.removeCreatedBefore(threshold);
        log.info("Idempotency cleanup on {}: removed {} key(s) created before {}", instance, removed, threshold);
    }
}
