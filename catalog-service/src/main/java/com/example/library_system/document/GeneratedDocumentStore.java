package com.example.library_system.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
public class GeneratedDocumentStore {

    private static final String SELECT = """
            SELECT document_type, source_id, source_version, file_name, content, sha256, created_at_utc, created_by
            FROM generated_documents
            WHERE document_type = ? AND source_id = ? AND source_version = ?""";

    private static final String INSERT = """
            INSERT INTO generated_documents
                (document_type, source_id, source_version, file_name, content, sha256, size_bytes, created_at_utc, created_by)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";

    private final JdbcTemplate jdbcTemplate;

    public GeneratedDocumentStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<StoredDocument> find(String documentType, long sourceId, String sourceVersion) {
        List<StoredDocument> found = jdbcTemplate.query(SELECT, (rs, i) -> new StoredDocument(
                rs.getString("document_type"),
                rs.getLong("source_id"),
                rs.getString("source_version"),
                rs.getString("file_name"),
                rs.getBytes("content"),
                rs.getString("sha256"),
                rs.getTimestamp("created_at_utc").toLocalDateTime().toInstant(ZoneOffset.UTC),
                rs.getString("created_by")), documentType, sourceId, sourceVersion);
        return found.stream().findFirst();
    }

    public void insert(StoredDocument document) {
        jdbcTemplate.update(INSERT, document.documentType(), document.sourceId(), document.sourceVersion(),
                document.fileName(), document.content(), document.sha256(), document.content().length,
                Timestamp.valueOf(LocalDateTime.ofInstant(document.createdAt(), ZoneOffset.UTC)),
                document.createdBy());
    }
}
