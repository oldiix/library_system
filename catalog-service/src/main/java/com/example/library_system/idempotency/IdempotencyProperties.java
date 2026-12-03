package com.example.library_system.idempotency;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "library.idempotency")
public record IdempotencyProperties(Duration retention) {

    public IdempotencyProperties {
        if (retention == null || retention.isZero() || retention.isNegative()) {
            throw new IllegalArgumentException("library.idempotency.retention must be a positive duration");
        }
    }
}
