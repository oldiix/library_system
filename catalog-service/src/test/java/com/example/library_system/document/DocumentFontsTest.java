package com.example.library_system.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentFontsTest {

    @Test
    void loadsBothConfiguredFonts() {
        DocumentFonts fonts = new DocumentFonts(
                new DocumentProperties("DejaVu Sans", "fonts/DejaVuSans.ttf", "fonts/DejaVuSans-Bold.ttf"));

        assertThat(fonts.family()).isEqualTo("DejaVu Sans");
    }

    @Test
    void failsWhenFontIsMissing() {
        DocumentProperties properties =
                new DocumentProperties("DejaVu Sans", "fonts/missing.ttf", "fonts/DejaVuSans-Bold.ttf");

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> new DocumentFonts(properties));

        assertThat(error.getMessage()).isEqualTo("Document font not found on classpath: fonts/missing.ttf");
    }

    @Test
    void failsWhenFileIsNotAFont() {
        DocumentProperties properties =
                new DocumentProperties("DejaVu Sans", "fonts/DejaVuSans-LICENSE.txt", "fonts/DejaVuSans-Bold.ttf");

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> new DocumentFonts(properties));

        assertThat(error.getMessage()).contains("is not a valid TrueType font");
    }

    @Test
    void rejectsBlankSettings() {
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentProperties(" ", "fonts/DejaVuSans.ttf", "fonts/DejaVuSans-Bold.ttf"));
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentProperties("DejaVu Sans", null, "fonts/DejaVuSans-Bold.ttf"));
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentProperties("DejaVu Sans", "fonts/DejaVuSans.ttf", ""));
    }
}
