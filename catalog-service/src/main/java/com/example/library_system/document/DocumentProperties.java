package com.example.library_system.document;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "library.documents")
public record DocumentProperties(String fontFamily, String regularFont, String boldFont) {

    public DocumentProperties {
        if (fontFamily == null || fontFamily.isBlank()) {
            throw new IllegalArgumentException("library.documents.font-family must be set");
        }
        if (regularFont == null || regularFont.isBlank()) {
            throw new IllegalArgumentException("library.documents.regular-font must be set");
        }
        if (boldFont == null || boldFont.isBlank()) {
            throw new IllegalArgumentException("library.documents.bold-font must be set");
        }
    }
}
