package com.example.library_system.document;

public record InvoiceLineView(int no, String title, String author, String isbn,
                              String unitPrice, int quantity, String lineTotal) {
}
