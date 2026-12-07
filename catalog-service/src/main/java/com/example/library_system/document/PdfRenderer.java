package com.example.library_system.document;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.util.Map;

@Component
public class PdfRenderer {

    public static final String MODEL_NAME = "doc";

    private static final Logger log = LoggerFactory.getLogger(PdfRenderer.class);

    private final Configuration freemarker;
    private final DocumentFonts fonts;

    public PdfRenderer(Configuration freemarker, DocumentFonts fonts) {
        this.freemarker = freemarker;
        this.fonts = fonts;
    }

    public byte[] render(String templateName, Object document) {
        String html = renderHtml(templateName, document);
        return toPdf(templateName, html);
    }

    String renderHtml(String templateName, Object document) {
        try {
            Template template = freemarker.getTemplate(templateName);
            StringWriter out = new StringWriter();
            template.process(Map.of(MODEL_NAME, document, "fontFamily", fonts.family()), out);
            return out.toString();
        } catch (IOException | TemplateException | RuntimeException e) {
            log.error("Template {} failed: {}", templateName, e.getMessage());
            throw new DocumentRenderingException(templateName, "Document template failed: " + templateName, e);
        }
    }

    byte[] toPdf(String templateName, String html) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useUriResolver(PdfRenderer::onlyEmbeddedResources);
            fonts.registerOn(builder);
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            log.error("PDF rendering of {} failed: {}", templateName, e.getMessage());
            throw new DocumentRenderingException(templateName, "PDF rendering failed: " + templateName, e);
        }
    }

    static String onlyEmbeddedResources(String baseUri, String uri) {
        if (uri != null && uri.startsWith("data:")) {
            return uri;
        }
        log.warn("Blocked external resource in document: {}", uri);
        return null;
    }
}
