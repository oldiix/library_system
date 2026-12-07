package com.example.library_system.document;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public class DocumentFormats {

    public static final String EMPTY = "—";

    private static final char NO_BREAK_SPACE = '\u00A0';

    private final ZoneId zone;
    private final Locale locale;
    private final DateTimeFormatter dateTime;
    private final DateTimeFormatter date;

    public DocumentFormats(ReportProperties properties) {
        this.zone = properties.zoneId();
        this.locale = properties.toLocale();
        this.dateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", locale);
        this.date = DateTimeFormatter.ofPattern("dd.MM.yyyy", locale);
    }

    public String money(BigDecimal value) {
        if (value == null) {
            return EMPTY;
        }
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(locale);
        symbols.setGroupingSeparator(NO_BREAK_SPACE);
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    public String dateTime(Instant instant) {
        return dateTime.format(instant.atZone(zone));
    }

    public String dateTime(LocalDateTime localDateTimeInZone) {
        return dateTime.format(localDateTimeInZone);
    }

    public String date(LocalDate value) {
        return value == null ? EMPTY : date.format(value);
    }

    public String text(String value) {
        return value == null || value.isBlank() ? EMPTY : value;
    }

    public String zoneName() {
        return zone.getId();
    }
}
