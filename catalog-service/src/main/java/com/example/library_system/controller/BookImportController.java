package com.example.library_system.controller;

import com.example.library_system.batch.BookImportService;
import com.example.library_system.dto.ImportStartedResponse;
import com.example.library_system.dto.ImportStatusResponse;
import com.example.library_system.dto.StartImportRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.security.Principal;

@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class BookImportController {

    private final BookImportService bookImportService;

    @PostMapping("/books")
    public ResponseEntity<ImportStartedResponse> start(@Valid @RequestBody StartImportRequest request,
                                                       @RequestParam(defaultValue = "false") boolean force,
                                                       Principal principal) {
        String launchedBy = principal == null ? "unknown" : principal.getName();
        ImportStartedResponse started = bookImportService.start(request.fileName(), force, launchedBy);
        return ResponseEntity.accepted()
                .location(URI.create(started.statusUrl()))
                .body(started);
    }

    @GetMapping("/{executionId}")
    public ImportStatusResponse status(@PathVariable Long executionId) {
        return bookImportService.status(executionId);
    }
}
