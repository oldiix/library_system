package com.example.library_system.batch;

import lombok.Getter;

@Getter
public class ImportAlreadyCompletedException extends RuntimeException {

    private final Long previousExecutionId;

    public ImportAlreadyCompletedException(String fileName, Long previousExecutionId) {
        super("Файл '" + fileName + "' з таким самим вмістом уже імпортовано (запуск #" + previousExecutionId
                + "). Для свідомого повторного імпорту додайте параметр force=true");
        this.previousExecutionId = previousExecutionId;
    }
}
