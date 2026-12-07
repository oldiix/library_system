package com.example.library_system.document;

import java.time.Instant;

public record StoredDocument(String documentType, long sourceId, String sourceVersion, String fileName,
                             byte[] content, String sha256, Instant createdAt, String createdBy) {
}
