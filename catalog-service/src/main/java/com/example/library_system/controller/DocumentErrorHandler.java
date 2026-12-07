package com.example.library_system.controller;

import com.example.library_system.document.DocumentRenderingException;
import com.example.library_system.document.ReportTooLargeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class DocumentErrorHandler {

    @ExceptionHandler(DocumentRenderingException.class)
    public ResponseEntity<Map<String, Object>> renderingFailed(DocumentRenderingException exception) {
        Map<String, Object> body = body(HttpStatus.INTERNAL_SERVER_ERROR,
                "Документ не сформовано: помилка шаблону або рендерингу. Спробуйте пізніше.");
        body.put("template", exception.getTemplate());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    @ExceptionHandler(ReportTooLargeException.class)
    public ResponseEntity<Map<String, Object>> tooLarge(ReportTooLargeException exception) {
        Map<String, Object> body = body(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        body.put("actualRows", exception.getActualRows());
        body.put("maxRows", exception.getMaxRows());
        body.put("hint", "Для повного списку використайте CSV-експорт: GET /api/reports/books/csv");
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    private static Map<String, Object> body(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return body;
    }
}
