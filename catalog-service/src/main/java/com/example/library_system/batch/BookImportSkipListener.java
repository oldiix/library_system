package com.example.library_system.batch;

import com.example.library_system.entity.Book;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.SkipListener;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.transform.IncorrectTokenCountException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class BookImportSkipListener implements SkipListener<BookImportRow, Book> {

    @Override
    public void onSkipInRead(Throwable throwable) {
        if (throwable instanceof FlatFileParseException parseError) {
            log.warn("Import: line {} skipped: {} (input: '{}')",
                    parseError.getLineNumber(), readReason(parseError), parseError.getInput());
        } else {
            log.warn("Import: a line was skipped while reading: {}", throwable.getMessage());
        }
    }

    @Override
    public void onSkipInProcess(BookImportRow row, Throwable throwable) {
        String reason = throwable instanceof InvalidImportRowException invalid ? invalid.getReason() : throwable.getMessage();
        log.warn("Import: line {} skipped: {}", row.lineNumber(), reason);
    }

    @Override
    public void onSkipInWrite(Book book, Throwable throwable) {
        log.warn("Import: book {} skipped while writing: {}", book.getIsbn(), throwable.getMessage());
    }

    static String readReason(FlatFileParseException parseError) {
        if (parseError.getCause() instanceof IncorrectTokenCountException tokens) {
            return "очікувалось " + tokens.getExpectedCount() + " колонок, а знайдено " + tokens.getActualCount();
        }
        return parseError.getCause() != null ? parseError.getCause().getMessage() : parseError.getMessage();
    }
}
