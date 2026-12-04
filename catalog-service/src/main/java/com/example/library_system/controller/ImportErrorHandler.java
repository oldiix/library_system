package com.example.library_system.controller;

import com.example.library_system.batch.ImportAlreadyCompletedException;
import com.example.library_system.batch.ImportAlreadyRunningException;
import com.example.library_system.batch.ImportExecutionNotFoundException;
import com.example.library_system.batch.ImportFileNotFoundException;
import com.example.library_system.batch.InvalidImportFileException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ImportErrorHandler {

    @ExceptionHandler(ImportAlreadyCompletedException.class)
    public ResponseEntity<Map<String, Object>> alreadyImported(ImportAlreadyCompletedException exception) {
        Map<String, Object> body = body(HttpStatus.CONFLICT, exception.getMessage());
        body.put("previousExecutionId", exception.getPreviousExecutionId());
        body.put("hint", "force=true");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(ImportAlreadyRunningException.class)
    public ResponseEntity<Map<String, Object>> alreadyRunning(ImportAlreadyRunningException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body(HttpStatus.CONFLICT, exception.getMessage()));
    }

    @ExceptionHandler(InvalidImportFileException.class)
    public ResponseEntity<Map<String, Object>> invalidFile(InvalidImportFileException exception) {
        return ResponseEntity.badRequest().body(body(HttpStatus.BAD_REQUEST, exception.getMessage()));
    }

    @ExceptionHandler({ImportFileNotFoundException.class, ImportExecutionNotFoundException.class})
    public ResponseEntity<Map<String, Object>> notFound(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body(HttpStatus.NOT_FOUND, exception.getMessage()));
    }

    private static Map<String, Object> body(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return body;
    }
}
