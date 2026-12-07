package com.example.library_system.document;

import java.util.List;

public record StockReportView(String documentNumber, String issuer, String reportName, String reportDate,
                              int threshold, int booksCount, List<String> titles, String reportGeneratedAt,
                              String documentIssuedAt, String issuedBy, String timeZone) {
}
