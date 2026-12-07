package com.example.library_system.document;

import java.util.List;

public record BooksReportView(String issuer, String generatedAt, String generatedBy, String timeZone,
                              int totalBooks, int totalCopies, int maxRows, List<BooksReportRow> rows) {
}
