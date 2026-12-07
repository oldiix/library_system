package com.example.library_system.document;

import freemarker.template.Configuration;
import freemarker.template.TemplateExceptionHandler;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;

public final class TestDocuments {

    public static final Instant NOW = Instant.parse("2026-12-07T22:30:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneId.of("Europe/Kyiv"));

    private TestDocuments() {
    }

    public static ReportProperties properties(int maxRows, String invoiceTemplate) {
        return new ReportProperties("Europe/Kyiv", "uk-UA", maxRows, 2, invoiceTemplate, "Бібліотека «Library System»");
    }

    public static ReportProperties properties() {
        return properties(500, "documents/invoice.ftlh");
    }

    public static DocumentFormats formats() {
        return new DocumentFormats(properties());
    }

    public static Configuration freemarker() {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_34);
        configuration.setClassForTemplateLoading(TestDocuments.class, "/templates");
        configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());
        configuration.setLocale(Locale.forLanguageTag("uk-UA"));
        configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        configuration.setLogTemplateExceptions(false);
        return configuration;
    }

    public static PdfRenderer renderer() {
        return new PdfRenderer(freemarker(), new DocumentFonts(
                new DocumentProperties("DejaVu Sans", "fonts/DejaVuSans.ttf", "fonts/DejaVuSans-Bold.ttf")));
    }

    public static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return normalize(new PDFTextStripper().getText(document));
        }
    }

    public static String pageText(byte[] pdf, int page) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(page);
            stripper.setEndPage(page);
            return normalize(stripper.getText(document));
        }
    }

    public static int pages(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return document.getNumberOfPages();
        }
    }

    private static String normalize(String text) {
        return text.replace('\u00A0', ' ').replaceAll("\\s+", " ");
    }
}
