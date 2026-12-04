package com.example.library_system.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class ImportFileResolver {

    private static final Pattern SAFE_FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,99}\\.csv");

    private final BookImportProperties properties;

    public Path resolve(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new InvalidImportFileException("Не вказано ім'я файлу імпорту");
        }
        if (!SAFE_FILE_NAME.matcher(fileName).matches() || fileName.contains("..")) {
            throw rejected(fileName);
        }
        Path directory = Path.of(properties.directory()).toAbsolutePath().normalize();
        Path file = directory.resolve(fileName).normalize();
        if (!file.startsWith(directory)) {
            throw rejected(fileName);
        }
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new ImportFileNotFoundException(fileName);
        }
        try {
            if (!file.toRealPath().startsWith(directory.toRealPath())) {
                throw rejected(fileName);
            }
        } catch (IOException exception) {
            throw new ImportFileNotFoundException(fileName);
        }
        return file;
    }

    private static InvalidImportFileException rejected(String fileName) {
        log.warn("Rejected import file name '{}': only a .csv file name from the import folder is allowed", fileName);
        return new InvalidImportFileException("Недопустиме ім'я файлу '" + fileName
                + "': дозволено лише ім'я .csv-файлу з папки імпорту, без шляхів і переходів між папками");
    }
}
