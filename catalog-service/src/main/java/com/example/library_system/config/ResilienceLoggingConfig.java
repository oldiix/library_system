package com.example.library_system.config;

import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class ResilienceLoggingConfig {

    @Bean
    public RegistryEventConsumer<Retry> retryEventLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<Retry> entryAddedEvent) {
                entryAddedEvent.getAddedEntry().getEventPublisher()
                        .onRetry(event -> log.warn("Retry '{}': attempt {} failed ({}), next attempt in {} ms",
                                event.getName(), event.getNumberOfRetryAttempts(),
                                reason(event.getLastThrowable()), event.getWaitInterval().toMillis()))
                        .onError(event -> log.error("Retry '{}': giving up after {} attempts ({})",
                                event.getName(), event.getNumberOfRetryAttempts(), reason(event.getLastThrowable())))
                        .onSuccess(event -> log.info("Retry '{}': succeeded after {} failed attempt(s)",
                                event.getName(), event.getNumberOfRetryAttempts()));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<Retry> entryRemoveEvent) {
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<Retry> entryReplacedEvent) {
            }
        };
    }

    static String reason(Throwable throwable) {
        return throwable == null ? "unknown" : throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
    }
}
