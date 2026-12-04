package com.example.library_system.batch;

import lombok.Getter;

@Getter
public class InvalidImportRowException extends RuntimeException {

    private final long lineNumber;
    private final String reason;

    public InvalidImportRowException(long lineNumber, String reason) {
        super("Рядок " + lineNumber + ": " + reason);
        this.lineNumber = lineNumber;
        this.reason = reason;
    }
}
