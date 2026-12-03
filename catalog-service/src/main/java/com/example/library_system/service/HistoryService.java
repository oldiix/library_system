package com.example.library_system.service;

import com.example.library_system.dto.AuthorVersionResponse;
import com.example.library_system.dto.BookVersionResponse;
import com.example.library_system.entity.Author;
import com.example.library_system.entity.Book;
import com.example.library_system.entity.LibraryRevision;
import com.example.library_system.repository.AuthorRepository;
import com.example.library_system.repository.BookRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HistoryService {

    @PersistenceContext
    private EntityManager entityManager;

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final Clock clock;

    public List<BookVersionResponse> bookHistory(Long bookId) {
        List<Object[]> rows = revisionsOf(Book.class, bookId);
        if (rows.isEmpty() && !bookRepository.existsById(bookId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Книгу з id " + bookId + " не знайдено ні в каталозі, ні в історії");
        }
        List<BookVersionResponse> versions = new ArrayList<>();
        Map<String, Object> previous = Map.of();
        for (Object[] row : rows) {
            Book book = (Book) row[0];
            LibraryRevision revision = (LibraryRevision) row[1];
            RevisionType type = (RevisionType) row[2];
            Map<String, Object> current = bookFields(book);
            versions.add(new BookVersionResponse(
                    revision.getId(), change(type), revision.getUsername(), changedAt(revision),
                    changedFields(type, previous, current),
                    book.getTitle(), book.getIsbn(), book.getPublicationYear(), (Long) current.get("authorId")));
            previous = current;
        }
        return versions;
    }

    public List<AuthorVersionResponse> authorHistory(Long authorId) {
        List<Object[]> rows = revisionsOf(Author.class, authorId);
        if (rows.isEmpty() && !authorRepository.existsById(authorId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Автора з id " + authorId + " не знайдено ні в каталозі, ні в історії");
        }
        List<AuthorVersionResponse> versions = new ArrayList<>();
        Map<String, Object> previous = Map.of();
        for (Object[] row : rows) {
            Author author = (Author) row[0];
            LibraryRevision revision = (LibraryRevision) row[1];
            RevisionType type = (RevisionType) row[2];
            Map<String, Object> current = authorFields(author);
            versions.add(new AuthorVersionResponse(
                    revision.getId(), change(type), revision.getUsername(), changedAt(revision),
                    changedFields(type, previous, current),
                    author.getFirstName(), author.getLastName(), author.getCountry()));
            previous = current;
        }
        return versions;
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> revisionsOf(Class<?> entityClass, Long id) {
        return AuditReaderFactory.get(entityManager).createQuery()
                .forRevisionsOfEntity(entityClass, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();
    }

    private static Map<String, Object> bookFields(Book book) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("title", book.getTitle());
        fields.put("isbn", book.getIsbn());
        fields.put("publicationYear", book.getPublicationYear());
        fields.put("authorId", book.getAuthor() == null ? null : book.getAuthor().getId());
        return fields;
    }

    private static Map<String, Object> authorFields(Author author) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("firstName", author.getFirstName());
        fields.put("lastName", author.getLastName());
        fields.put("country", author.getCountry());
        return fields;
    }

    private static List<String> changedFields(RevisionType type, Map<String, Object> previous,
                                              Map<String, Object> current) {
        if (type == RevisionType.DEL) {
            return List.of();
        }
        return current.keySet().stream()
                .filter(field -> !Objects.equals(previous.get(field), current.get(field)))
                .toList();
    }

    private static String change(RevisionType type) {
        return switch (type) {
            case ADD -> "CREATED";
            case MOD -> "UPDATED";
            case DEL -> "DELETED";
        };
    }

    private LocalDateTime changedAt(LibraryRevision revision) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(revision.getTimestamp()), clock.getZone());
    }
}
