package com.example.library_system.controller;

import com.example.library_system.document.PdfDocument;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class DocumentResponses {

    public static final String SOURCE_HEADER = "X-Document-Source";
    public static final String SHA256_HEADER = "X-Document-Sha256";
    public static final String CREATED_AT_HEADER = "X-Document-Created-At";

    private DocumentResponses() {
    }

    public static ResponseEntity<byte[]> pdf(PdfDocument document) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(document.fileName()).build().toString())
                .header(SOURCE_HEADER, document.source())
                .header(SHA256_HEADER, document.sha256())
                .header(CREATED_AT_HEADER, document.createdAt().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(document.content().length)
                .body(document.content());
    }
}
