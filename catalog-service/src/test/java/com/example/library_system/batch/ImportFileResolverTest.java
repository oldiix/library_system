package com.example.library_system.batch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImportFileResolverTest {

    @TempDir
    Path root;

    private Path importDirectory;
    private ImportFileResolver resolver;

    @BeforeEach
    void setUp() throws IOException {
        importDirectory = Files.createDirectory(root.resolve("imports"));
        Files.writeString(importDirectory.resolve("books-2026-12.csv"), "isbn,title");
        Files.writeString(root.resolve("secret.csv"), "outside the import folder");
        resolver = new ImportFileResolver(new BookImportProperties(importDirectory.toString(), 5, 10, null));
    }

    @Test
    void fileFromTheImportFolder_isResolved() {
        Path file = resolver.resolve("books-2026-12.csv");

        assertThat(file).isEqualTo(importDirectory.toAbsolutePath().normalize().resolve("books-2026-12.csv"));
        assertThat(file).exists();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../secret.csv",
            "..\\secret.csv",
            "imports/../../secret.csv",
            "/etc/passwd",
            "C:\\Windows\\win.ini",
            "%2e%2e%2fsecret.csv",
            "books..csv",
            ".hidden.csv",
            "books-2026-12.txt",
            "../../src/main/resources/application.yml"
    })
    void pathTraversalAndForeignFiles_areRejected(String fileName) {
        InvalidImportFileException exception = assertThrows(InvalidImportFileException.class,
                () -> resolver.resolve(fileName));

        assertThat(exception.getMessage()).contains("Недопустиме ім'я файлу");
    }

    @Test
    void blankName_isRejected() {
        assertThrows(InvalidImportFileException.class, () -> resolver.resolve(" "));
        assertThrows(InvalidImportFileException.class, () -> resolver.resolve(null));
    }

    @Test
    void missingFile_isNotFound() {
        assertThrows(ImportFileNotFoundException.class, () -> resolver.resolve("no-such-file.csv"));
    }

    @Test
    void directoryWithCsvName_isNotFound() throws IOException {
        Files.createDirectory(importDirectory.resolve("folder.csv"));

        assertThrows(ImportFileNotFoundException.class, () -> resolver.resolve("folder.csv"));
    }
}
