package com.example.library_system.controller;

import com.example.library_system.document.StockReportDocumentService;
import com.example.library_system.web.AuthenticatedUser;
import com.example.library_system.web.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports/stock")
@RequiredArgsConstructor
public class StockReportDocumentController {

    private final StockReportDocumentService documentService;

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @CurrentUser AuthenticatedUser user) {
        return DocumentResponses.pdf(documentService.pdf(id, user));
    }
}
