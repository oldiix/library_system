package com.example.library_system.service;

import com.example.library_system.dto.BookDbVersionResponse;
import com.example.library_system.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookDbVersionServiceTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final BookDbVersionService service = new BookDbVersionService(jdbcTemplate, bookRepository);

    private static final BookDbVersionResponse INSERTED = new BookDbVersionResponse(1, "INSERT", "Сон", "978-966-01-0205-4",
            1844, 3, 1L, "import:books", "library_user@%", LocalDateTime.of(2026, 12, 4, 18, 0));

    @Test
    @SuppressWarnings("unchecked")
    void versionsOfABook_areReadFromTheTriggerTable() {
        when(jdbcTemplate.query(eq(BookDbVersionService.SELECT_VERSIONS), any(RowMapper.class), eq(5L)))
                .thenReturn(List.of(INSERTED));

        assertThat(service.versions(5L)).containsExactly(INSERTED);
    }

    @Test
    @SuppressWarnings("unchecked")
    void bookWithoutVersions_returnsEmptyList() {
        when(jdbcTemplate.query(eq(BookDbVersionService.SELECT_VERSIONS), any(RowMapper.class), eq(1L)))
                .thenReturn(List.of());
        when(bookRepository.existsById(1L)).thenReturn(true);

        assertThat(service.versions(1L)).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void unknownBook_isNotFound() {
        when(jdbcTemplate.query(eq(BookDbVersionService.SELECT_VERSIONS), any(RowMapper.class), eq(999L)))
                .thenReturn(List.of());
        when(bookRepository.existsById(999L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.versions(999L));

        assertThat(exception.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void rowIsMappedToAVersion() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getInt("version_no")).thenReturn(2);
        when(row.getString("operation")).thenReturn("UPDATE");
        when(row.getString("title")).thenReturn("Сон");
        when(row.getString("isbn")).thenReturn("978-966-01-0205-4");
        when(row.getObject("publication_year", Integer.class)).thenReturn(1844);
        when(row.getObject("available_copies", Integer.class)).thenReturn(1);
        when(row.getObject("author_id", Long.class)).thenReturn(1L);
        when(row.getString("changed_by")).thenReturn("alice");
        when(row.getString("db_user")).thenReturn("library_user@%");
        when(row.getTimestamp("changed_at")).thenReturn(Timestamp.valueOf(LocalDateTime.of(2026, 12, 4, 18, 5)));

        BookDbVersionResponse version = BookDbVersionService.map(row, 0);

        assertThat(version.versionNo()).isEqualTo(2);
        assertThat(version.operation()).isEqualTo("UPDATE");
        assertThat(version.availableCopies()).isEqualTo(1);
        assertThat(version.changedBy()).isEqualTo("alice");
        assertThat(version.changedAt()).isEqualTo(LocalDateTime.of(2026, 12, 4, 18, 5));
    }
}
