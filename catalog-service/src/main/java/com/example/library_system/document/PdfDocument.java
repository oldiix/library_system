package com.example.library_system.document;

import java.time.Instant;

public record PdfDocument(String fileName, byte[] content, String source, String sha256, Instant createdAt) {

    public static final String GENERATED = "generated";
    public static final String STORED = "stored";

    public static PdfDocument generated(String fileName, byte[] content, Instant createdAt) {
        return new PdfDocument(fileName, content, GENERATED, Sha256.hex(content), createdAt);
    }
}
