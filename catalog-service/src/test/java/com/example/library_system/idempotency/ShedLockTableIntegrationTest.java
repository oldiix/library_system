package com.example.library_system.idempotency;

import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ShedLockTableIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanUp() {
        new JdbcTemplate(dataSource).update("DELETE FROM shedlock");
    }

    @Test
    void secondInstanceCannotTakeTheLockWhileTheFirstHoldsIt() {
        LockProvider instanceA = provider();
        LockProvider instanceB = provider();

        Optional<SimpleLock> lockA = instanceA.lock(configuration(Duration.ZERO));
        Optional<SimpleLock> lockB = instanceB.lock(configuration(Duration.ZERO));

        assertThat(lockA).isPresent();
        assertThat(lockB).isEmpty();

        lockA.get().unlock();
        assertThat(instanceB.lock(configuration(Duration.ZERO))).isPresent();
    }

    @Test
    void lockAtLeastFor_keepsTheLockAfterAFastRun() {
        LockProvider instanceA = provider();
        LockProvider instanceB = provider();

        instanceA.lock(configuration(Duration.ofSeconds(30))).orElseThrow().unlock();

        assertThat(instanceB.lock(configuration(Duration.ZERO))).isEmpty();
    }

    @Test
    void lockIsStoredInTheShedlockTable() {
        provider().lock(configuration(Duration.ZERO)).orElseThrow();

        Integer rows = new JdbcTemplate(dataSource).queryForObject(
                "SELECT COUNT(*) FROM shedlock WHERE name = ?", Integer.class, IdempotencyCleanupJob.LOCK_NAME);
        assertThat(rows).isEqualTo(1);
    }

    private LockProvider provider() {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }

    private static LockConfiguration configuration(Duration lockAtLeastFor) {
        return new LockConfiguration(Instant.now(), IdempotencyCleanupJob.LOCK_NAME, Duration.ofMinutes(1), lockAtLeastFor);
    }
}
