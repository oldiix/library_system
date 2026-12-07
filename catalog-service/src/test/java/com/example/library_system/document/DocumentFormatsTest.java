package com.example.library_system.document;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentFormatsTest {

    private final DocumentFormats formats = TestDocuments.formats();

    @Test
    void moneyUsesUkrainianSeparators() {
        assertThat(formats.money(new BigDecimal("1234.5"))).isEqualTo("1\u00A0234,50");
        assertThat(formats.money(new BigDecimal("712.50"))).isEqualTo("712,50");
        assertThat(formats.money(new BigDecimal("0.005"))).isEqualTo("0,01");
        assertThat(formats.money(null)).isEqualTo("—");
    }

    @Test
    void utcInstantIsPrintedInConfiguredZone() {
        assertThat(formats.dateTime(Instant.parse("2026-12-07T22:30:00Z"))).isEqualTo("08.12.2026 00:30");
        assertThat(formats.dateTime(Instant.parse("2026-07-01T09:00:00Z"))).isEqualTo("01.07.2026 12:00");
        assertThat(formats.zoneName()).isEqualTo("Europe/Kyiv");
    }

    @Test
    void datesAndEmptyText() {
        assertThat(formats.date(LocalDate.of(2026, 12, 7))).isEqualTo("07.12.2026");
        assertThat(formats.text(" ")).isEqualTo("—");
        assertThat(formats.text("978-966")).isEqualTo("978-966");
    }

    @Test
    void reportPropertiesRejectWrongSettings() {
        assertThrows(Exception.class, () -> new ReportProperties("Mars/Base", "uk-UA", 10, 10, "t", "i"));
        assertThrows(IllegalArgumentException.class, () -> new ReportProperties("Europe/Kyiv", "uk-UA", 0, 10, "t", "i"));
        assertThrows(IllegalArgumentException.class, () -> new ReportProperties("Europe/Kyiv", "uk-UA", 10, 0, "t", "i"));
        assertThrows(IllegalArgumentException.class, () -> new ReportProperties("Europe/Kyiv", "uk-UA", 10, 10, " ", "i"));
        assertThat(new ReportProperties("Europe/Kyiv", "uk-UA", 10, 10, "t", null).issuer()).isEqualTo("Library System");
    }
}
