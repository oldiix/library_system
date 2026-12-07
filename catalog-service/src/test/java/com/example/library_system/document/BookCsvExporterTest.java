package com.example.library_system.document;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class BookCsvExporterTest {

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;
    private Long authorId;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM books WHERE author_id = ?", authorId);
        jdbc.update("DELETE FROM authors WHERE id = ?", authorId);
    }

    @Test
    void exportsAllBooksPageByPageWithBomHeaderAndEscaping() throws Exception {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO authors (first_name, last_name, country) VALUES ('Іван', 'Франко', 'Україна')");
        authorId = jdbc.queryForObject("SELECT MAX(id) FROM authors", Long.class);
        insertBook("Звичайна книга", "978-966-55-0001-1", 1900, 3, "199.90");
        insertBook("Назва; з крапкою з комою", null, null, 1, null);
        insertBook("Цитата \"в лапках\"", "978-966-55-0003-3", 1910, 2, "100.00");
        insertBook("=HYPERLINK(\"http://evil\")", "978-966-55-0004-4", 1920, 0, "50.00");
        long expected = jdbc.queryForObject("SELECT COUNT(*) FROM books", Long.class);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long written = new BookCsvExporter(jdbc, TestDocuments.properties()).write(out);

        byte[] bytes = out.toByteArray();
        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
        assertThat(bytes[1]).isEqualTo((byte) 0xBB);
        assertThat(bytes[2]).isEqualTo((byte) 0xBF);
        String csv = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        List<String> lines = csv.lines().toList();
        assertThat(written).isEqualTo(expected);
        assertThat(lines).hasSize((int) expected + 1);
        assertThat(lines.get(0)).isEqualTo(BookCsvExporter.HEADER);
        assertThat(csv).contains(";Звичайна книга;Іван Франко;978-966-55-0001-1;1900;3;199,90\r\n");
        assertThat(csv).contains(";\"Назва; з крапкою з комою\";Іван Франко;;;1;\r\n");
        assertThat(csv).contains(";\"Цитата \"\"в лапках\"\"\";Іван Франко;");
        assertThat(csv).contains(";\"'=HYPERLINK(\"\"http://evil\"\")\";");
    }

    @Test
    void textAndNumberFormatting() {
        jdbc = new JdbcTemplate(dataSource);
        authorId = -1L;
        assertThat(BookCsvExporter.text(null)).isEmpty();
        assertThat(BookCsvExporter.text("+380")).isEqualTo("'+380");
        assertThat(BookCsvExporter.text("рядок\nдругий")).isEqualTo("\"рядок\nдругий\"");
        assertThat(BookCsvExporter.number(new BigDecimal("12.50"))).isEqualTo("12,50");
        assertThat(BookCsvExporter.number(null)).isEmpty();
    }

    private void insertBook(String title, String isbn, Integer year, int copies, String price) {
        jdbc.update("INSERT INTO books (title, isbn, publication_year, available_copies, price, author_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                title, isbn, year, copies, price == null ? null : new BigDecimal(price), authorId);
    }
}
