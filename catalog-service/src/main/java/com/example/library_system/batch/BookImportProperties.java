package com.example.library_system.batch;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "library.import")
public record BookImportProperties(String directory, int chunkSize, int skipLimit, String identity) {

    public static final String DEFAULT_IDENTITY = "import:books";

    public BookImportProperties {
        if (directory == null || directory.isBlank()) {
            throw new IllegalArgumentException("library.import.directory must be set");
        }
        if (chunkSize < 1) {
            throw new IllegalArgumentException("library.import.chunk-size must be at least 1");
        }
        if (skipLimit < 0) {
            throw new IllegalArgumentException("library.import.skip-limit must not be negative");
        }
        if (identity == null || identity.isBlank()) {
            identity = DEFAULT_IDENTITY;
        }
    }
}
