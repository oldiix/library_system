package com.example.library_system.controller;

import com.example.library_system.document.InvoiceService;
import com.example.library_system.web.AuthenticatedUser;
import com.example.library_system.web.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping("/{id}/invoice")
    public ResponseEntity<byte[]> invoice(@PathVariable Long id, @CurrentUser AuthenticatedUser user) {
        return DocumentResponses.pdf(invoiceService.invoice(id, user));
    }
}
