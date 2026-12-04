package com.example.library_system.batch;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "library.import")
public record BookImportProperties(String directory, int chunkSize) {

    public BookImportProperties {
        if (directory == null || directory.isBlank()) {
            throw new IllegalArgumentException("library.import.directory must be set");
        }
        if (chunkSize < 1) {
            throw new IllegalArgumentException("library.import.chunk-size must be at least 1");
        }
    }
}
