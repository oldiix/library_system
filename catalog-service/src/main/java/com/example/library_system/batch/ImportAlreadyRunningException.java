package com.example.library_system.batch;

public class ImportAlreadyRunningException extends RuntimeException {

    public ImportAlreadyRunningException(String fileName) {
        super("Імпорт файлу '" + fileName + "' вже виконується");
    }
}
