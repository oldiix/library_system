package com.example.library_system.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class BookCsvExporter {

    public static final char SEPARATOR = ';';
    public static final String LINE_END = "\r\n";
    public static final String HEADER = "id;title;author;isbn;publicationYear;availableCopies;price";

    static final String PAGE_SQL = """
            SELECT b.id, b.title, a.first_name, a.last_name, b.isbn, b.publication_year,
                   b.available_copies, b.price
            FROM books b JOIN authors a ON a.id = b.author_id
            WHERE b.id > ?
            ORDER BY b.id
            LIMIT ?""";

    private static final Logger log = LoggerFactory.getLogger(BookCsvExporter.class);

    private final JdbcTemplate jdbcTemplate;
    private final int pageSize;

    public BookCsvExporter(JdbcTemplate jdbcTemplate, ReportProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.pageSize = properties.csvPageSize();
    }

    public long write(OutputStream out) throws IOException {
        long started = System.currentTimeMillis();
        Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        writer.write('\uFEFF');
        writer.write(HEADER);
        writer.write(LINE_END);
        long lastId = 0;
        long rows = 0;
        int pages = 0;
        while (true) {
            List<Row> page = jdbcTemplate.query(PAGE_SQL, (rs, i) -> new Row(
                    rs.getLong("id"),
                    rs.getString("title"),
                    rs.getString("first_name") + " " + rs.getString("last_name"),
                    rs.getString("isbn"),
                    (Integer) rs.getObject("publication_year", Integer.class),
                    rs.getInt("available_copies"),
                    rs.getBigDecimal("price")), lastId, pageSize);
            pages++;
            for (Row row : page) {
                writer.write(row.toCsv());
                writer.write(LINE_END);
            }
            writer.flush();
            rows += page.size();
            if (page.size() < pageSize) {
                break;
            }
            lastId = page.get(page.size() - 1).id();
        }
        log.info("CSV export: {} books in {} pages of {} rows, {} ms", rows, pages, pageSize,
                System.currentTimeMillis() - started);
        return rows;
    }

    static String text(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        if (!safe.isEmpty() && "=+-@\t\r".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        if (safe.indexOf(SEPARATOR) >= 0 || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            safe = "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    static String number(BigDecimal value) {
        return value == null ? "" : value.toPlainString().replace('.', ',');
    }

    record Row(long id, String title, String author, String isbn, Integer year, int copies, BigDecimal price) {

        String toCsv() {
            return id + ";" + text(title) + ";" + text(author) + ";" + text(isbn) + ";"
                    + (year == null ? "" : year) + ";" + copies + ";" + number(price);
        }
    }
}
