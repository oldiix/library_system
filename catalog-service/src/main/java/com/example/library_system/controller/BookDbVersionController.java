package com.example.library_system.controller;

import com.example.library_system.dto.BookDbVersionResponse;
import com.example.library_system.service.BookDbVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class BookDbVersionController {

    private final BookDbVersionService bookDbVersionService;

    @GetMapping("/api/books/{id}/db-versions")
    public List<BookDbVersionResponse> dbVersions(@PathVariable Long id) {
        return bookDbVersionService.versions(id);
    }
}
