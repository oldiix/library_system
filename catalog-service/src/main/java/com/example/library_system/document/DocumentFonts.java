package com.example.library_system.document;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

@Component
public class DocumentFonts {

    static final String REQUIRED_GLYPHS = "АБВГҐДЕЄЖЗИІЇЙабвгґдеєжзиіїй№₴";

    private static final Logger log = LoggerFactory.getLogger(DocumentFonts.class);

    private final String family;
    private final byte[] regular;
    private final byte[] bold;

    public DocumentFonts(DocumentProperties properties) {
        this.family = properties.fontFamily();
        this.regular = load(properties.regularFont());
        this.bold = load(properties.boldFont());
        log.info("Document fonts loaded: {} (regular: {}, bold: {})",
                family, properties.regularFont(), properties.boldFont());
    }

    public String family() {
        return family;
    }

    public void registerOn(PdfRendererBuilder builder) {
        builder.useFont(() -> new ByteArrayInputStream(regular), family, 400, FontStyle.NORMAL, true);
        builder.useFont(() -> new ByteArrayInputStream(bold), family, 700, FontStyle.NORMAL, true);
    }

    static byte[] load(String location) {
        ClassPathResource resource = new ClassPathResource(location);
        if (!resource.exists()) {
            throw new IllegalStateException("Document font not found on classpath: " + location);
        }
        byte[] bytes;
        try (InputStream in = resource.getInputStream()) {
            bytes = in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Document font cannot be read: " + location, e);
        }
        Font font;
        try {
            font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
        } catch (FontFormatException | IOException e) {
            throw new IllegalStateException("Document font is not a valid TrueType font: " + location, e);
        }
        int missing = font.canDisplayUpTo(REQUIRED_GLYPHS);
        if (missing >= 0) {
            throw new IllegalStateException("Document font " + location
                    + " has no glyph for '" + REQUIRED_GLYPHS.charAt(missing) + "'");
        }
        return bytes;
    }
}
