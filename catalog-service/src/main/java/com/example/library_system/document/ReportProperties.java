package com.example.library_system.document;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.Locale;

@ConfigurationProperties(prefix = "library.reports")
public record ReportProperties(String timeZone, String locale, int maxRows, int csvPageSize,
                               String invoiceTemplate, String issuer) {

    public ReportProperties {
        if (timeZone == null || timeZone.isBlank()) {
            throw new IllegalArgumentException("library.reports.time-zone must be set");
        }
        ZoneId.of(timeZone);
        if (locale == null || locale.isBlank()) {
            throw new IllegalArgumentException("library.reports.locale must be set");
        }
        if (maxRows < 1) {
            throw new IllegalArgumentException("library.reports.max-rows must be at least 1");
        }
        if (csvPageSize < 1 || csvPageSize > 10_000) {
            throw new IllegalArgumentException("library.reports.csv-page-size must be between 1 and 10000");
        }
        if (invoiceTemplate == null || invoiceTemplate.isBlank()) {
            throw new IllegalArgumentException("library.reports.invoice-template must be set");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "Library System";
        }
    }

    public ZoneId zoneId() {
        return ZoneId.of(timeZone);
    }

    public Locale toLocale() {
        return Locale.forLanguageTag(locale);
    }
}
