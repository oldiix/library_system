package com.example.library_system.document;

import freemarker.template.Configuration;
import freemarker.template.TemplateExceptionHandler;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PdfRendererTest {

    private static final String UKRAINIAN = "Привіт, Україно! Ґанок, їжак, Єва — 125,50 ₴";

    private PdfRenderer renderer;

    @BeforeEach
    void setUp() {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_32);
        configuration.setClassForTemplateLoading(PdfRendererTest.class, "/templates");
        configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());
        configuration.setLocale(Locale.forLanguageTag("uk-UA"));
        configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        configuration.setLogTemplateExceptions(false);
        DocumentFonts fonts = new DocumentFonts(
                new DocumentProperties("DejaVu Sans", "fonts/DejaVuSans.ttf", "fonts/DejaVuSans-Bold.ttf"));
        renderer = new PdfRenderer(configuration, fonts);
    }

    @Test
    void rendersUkrainianTextWithEmbeddedFont() throws IOException {
        byte[] pdf = renderer.render("test/font-check.ftlh", Map.of("title", UKRAINIAN));

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(textOf(document)).contains(UKRAINIAN);
            assertThat(fontNames(document)).anyMatch(name -> name.contains("DejaVuSans"));
        }
    }

    @Test
    void escapesHtmlFromData() throws IOException {
        byte[] pdf = renderer.render("test/font-check.ftlh", Map.of("title", "<b>Tom & Jerry</b>"));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(textOf(document)).contains("<b>Tom & Jerry</b>");
        }
    }

    @Test
    void missingTemplateIsReportedAsRenderingError() {
        DocumentRenderingException error = assertThrows(DocumentRenderingException.class,
                () -> renderer.render("test/missing.ftlh", Map.of("title", "x")));

        assertThat(error.getTemplate()).isEqualTo("test/missing.ftlh");
    }

    @Test
    void missingValueInTemplateIsReportedAsRenderingError() {
        assertThrows(DocumentRenderingException.class,
                () -> renderer.render("test/font-check.ftlh", Map.of()));
    }

    @Test
    void malformedHtmlIsReportedAsRenderingError() {
        assertThrows(DocumentRenderingException.class,
                () -> renderer.toPdf("broken", "<html><body><p>unclosed</body>"));
    }

    @Test
    void externalResourcesAreNotLoaded() {
        assertThat(PdfRenderer.onlyEmbeddedResources(null, "http://169.254.169.254/latest/meta-data")).isNull();
        assertThat(PdfRenderer.onlyEmbeddedResources(null, "file:///etc/passwd")).isNull();
        assertThat(PdfRenderer.onlyEmbeddedResources(null, "data:image/png;base64,AAAA"))
                .isEqualTo("data:image/png;base64,AAAA");
    }

    @Test
    void documentWithExternalImageIsStillRenderedWithoutIt() throws IOException {
        String html = "<html xmlns=\"http://www.w3.org/1999/xhtml\">"
                + "<head><style>body { font-family: 'DejaVu Sans'; }</style></head><body>"
                + "<p>Логотип</p><img src=\"http://169.254.169.254/logo.png\"/></body></html>";

        byte[] pdf = renderer.toPdf("ssrf-check", html);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(textOf(document)).contains("Логотип");
        }
    }

    private static String textOf(PDDocument document) throws IOException {
        return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
    }

    private static List<String> fontNames(PDDocument document) throws IOException {
        List<String> names = new ArrayList<>();
        PDResources resources = document.getPage(0).getResources();
        for (var name : resources.getFontNames()) {
            PDFont font = resources.getFont(name);
            names.add(font.getName());
        }
        return names;
    }
}
