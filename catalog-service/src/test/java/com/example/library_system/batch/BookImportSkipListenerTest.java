package com.example.library_system.batch;

import com.example.library_system.entity.Book;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.transform.IncorrectTokenCountException;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class BookImportSkipListenerTest {

    private final BookImportSkipListener listener = new BookImportSkipListener();

    @Test
    void invalidRow_isLoggedWithLineNumberAndReason(CapturedOutput output) {
        BookImportRow row = new BookImportRow(7, "978-966-01-0216-9", "Бояриня", "1913", "-3", "Леся", "Українка");

        listener.onSkipInProcess(row, new InvalidImportRowException(7, "кількість примірників -3 поза межами 0–10000"));

        assertThat(output).contains("Import: line 7 skipped: кількість примірників -3 поза межами 0–10000");
    }

    @Test
    void lineWithWrongColumnCount_isLoggedWithLineNumberAndColumns(CapturedOutput output) {
        FlatFileParseException parseError = new FlatFileParseException("Parsing error",
                new IncorrectTokenCountException(6, 5, "978-966-01-0214-5,Марина,1848,2,Тарас"),
                "978-966-01-0214-5,Марина,1848,2,Тарас", 5);

        listener.onSkipInRead(parseError);

        assertThat(output).contains("Import: line 5 skipped: очікувалось 6 колонок, а знайдено 5");
    }

    @Test
    void otherReadError_isLoggedWithItsMessage(CapturedOutput output) {
        listener.onSkipInRead(new IllegalStateException("broken stream"));

        assertThat(output).contains("broken stream");
    }

    @Test
    void writeError_isLoggedWithIsbn(CapturedOutput output) {
        Book book = new Book();
        book.setIsbn("978-966-01-0201-6");

        listener.onSkipInWrite(book, new IllegalStateException("constraint"));

        assertThat(output).contains("book 978-966-01-0201-6 skipped while writing: constraint");
    }
}
