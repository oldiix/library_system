package com.example.library_system.service;

import com.example.library_system.dto.BookDbVersionResponse;
import com.example.library_system.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookDbVersionService {

    static final String SELECT_VERSIONS = """
            SELECT version_no, operation, title, isbn, publication_year, available_copies, author_id,
                   changed_by, db_user, changed_at
            FROM book_db_versions
            WHERE book_id = ?
            ORDER BY version_no
            """;

    private final JdbcTemplate jdbcTemplate;
    private final BookRepository bookRepository;

    public List<BookDbVersionResponse> versions(Long bookId) {
        List<BookDbVersionResponse> versions = jdbcTemplate.query(SELECT_VERSIONS, BookDbVersionService::map, bookId);
        if (versions.isEmpty() && !bookRepository.existsById(bookId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Книгу з id " + bookId + " не знайдено ні в каталозі, ні у версіях бази");
        }
        return versions;
    }

    static BookDbVersionResponse map(ResultSet row, int rowNumber) throws SQLException {
        Timestamp changedAt = row.getTimestamp("changed_at");
        return new BookDbVersionResponse(
                row.getInt("version_no"),
                row.getString("operation"),
                row.getString("title"),
                row.getString("isbn"),
                row.getObject("publication_year", Integer.class),
                row.getObject("available_copies", Integer.class),
                row.getObject("author_id", Long.class),
                row.getString("changed_by"),
                row.getString("db_user"),
                changedAt == null ? null : changedAt.toLocalDateTime());
    }
}
