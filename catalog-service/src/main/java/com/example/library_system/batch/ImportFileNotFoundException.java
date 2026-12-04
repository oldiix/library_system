package com.example.library_system.batch;

public class ImportFileNotFoundException extends RuntimeException {

    public ImportFileNotFoundException(String fileName) {
        super("Файл '" + fileName + "' не знайдено в папці імпорту");
    }
}
