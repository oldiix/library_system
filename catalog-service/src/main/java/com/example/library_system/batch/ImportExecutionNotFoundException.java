package com.example.library_system.batch;

public class ImportExecutionNotFoundException extends RuntimeException {

    public ImportExecutionNotFoundException(Long executionId) {
        super("Запуску імпорту #" + executionId + " не знайдено");
    }
}
