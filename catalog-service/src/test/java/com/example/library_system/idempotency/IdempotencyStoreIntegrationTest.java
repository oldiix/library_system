package com.example.library_system.idempotency;

import com.example.library_system.entity.IdempotencyRecord;
import com.example.library_system.repository.IdempotencyRecordRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IdempotencyStore.class, IdempotencyStoreIntegrationTest.FixedClockConfig.class})
class IdempotencyStoreIntegrationTest {

    private static final String KEY = "order-7f3c";
    private static final String HASH = "a".repeat(64);

    @Autowired
    private IdempotencyStore store;

    @Autowired
    private IdempotencyRecordRepository repository;

    @AfterEach
    void cleanUp() {
        repository.deleteAll();
    }

    @Test
    void reserveAndComplete_storedResponseIsFoundByOwnerAndKey() {
        IdempotencyRecord reserved = store.reserve("alice", KEY, "POST", "/api/books", HASH).orElseThrow();
        store.complete(reserved, 201, "application/json", "{\"id\":42}");

        IdempotencyRecord stored = store.find("alice", KEY).orElseThrow();

        assertThat(stored.isCompleted()).isTrue();
        assertThat(stored.getResponseStatus()).isEqualTo(201);
        assertThat(stored.getResponseBody()).isEqualTo("{\"id\":42}");
        assertThat(stored.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 3, 12, 0));
        assertThat(stored.getRequestHash()).isEqualTo(HASH);
        assertThat(stored.matches(HASH)).isTrue();
        assertThat(stored.matches("b".repeat(64))).isFalse();
    }

    @Test
    void sameKeyOfSameUser_canBeReservedOnlyOnce() {
        Optional<IdempotencyRecord> first = store.reserve("alice", KEY, "POST", "/api/books", HASH);
        Optional<IdempotencyRecord> second = store.reserve("alice", KEY, "POST", "/api/books", HASH);

        assertThat(first).isPresent();
        assertThat(second).isEmpty();
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void sameKeyOfDifferentUsers_areSeparateRecords() {
        assertThat(store.reserve("alice", KEY, "POST", "/api/books", HASH)).isPresent();
        assertThat(store.reserve("bob", KEY, "POST", "/api/books", HASH)).isPresent();

        assertThat(repository.count()).isEqualTo(2);
        assertThat(store.find("bob", KEY)).isPresent();
    }

    @Test
    void releasedKey_canBeUsedAgain() {
        IdempotencyRecord reserved = store.reserve("alice", KEY, "POST", "/api/books", HASH).orElseThrow();
        store.release(reserved);

        assertThat(store.find("alice", KEY)).isEmpty();
        assertThat(store.reserve("alice", KEY, "POST", "/api/books", HASH)).isPresent();
    }

    @Test
    void removeCreatedBefore_deletesOnlyOldKeys() {
        IdempotencyRecord old = store.reserve("alice", "old-key", "POST", "/api/books", HASH).orElseThrow();
        old.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        repository.save(old);
        store.reserve("alice", KEY, "POST", "/api/books", HASH).orElseThrow();

        int removed = store.removeCreatedBefore(LocalDateTime.of(2026, 12, 2, 12, 0));

        assertThat(removed).isEqualTo(1);
        assertThat(store.find("alice", "old-key")).isEmpty();
        assertThat(store.find("alice", KEY)).isPresent();
    }

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneId.of("Europe/Kyiv"));
        }
    }
}
