package com.example.library_system.controller;

import com.example.library_system.dto.AuthorVersionResponse;
import com.example.library_system.dto.BookVersionResponse;
import com.example.library_system.service.HistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class HistoryController {

    private final HistoryService historyService;

    @GetMapping("/api/books/{id}/history")
    public List<BookVersionResponse> bookHistory(@PathVariable Long id) {
        return historyService.bookHistory(id);
    }

    @GetMapping("/api/authors/{id}/history")
    public List<AuthorVersionResponse> authorHistory(@PathVariable Long id) {
        return historyService.authorHistory(id);
    }
}
