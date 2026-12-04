package com.example.library_system.auditing;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class BookDbVersioningMigrationTest {

    private static final String CHANGESET = "db/changelog/changes/012-create-book-db-versioning-triggers.yaml";

    @Test
    void masterChangelog_includesTheTriggerChangeset() throws IOException {
        assertThat(read("db/changelog/db.changelog-master.yaml")).contains(CHANGESET);
    }

    @Test
    void changeset_createsVersionTableFunctionAndThreeTriggersForMysqlOnly() throws IOException {
        String changeset = read(CHANGESET);

        assertThat(changeset).contains("dbms: mysql")
                .contains("tableName: book_db_versions")
                .contains("CREATE FUNCTION next_book_version(p_book_id BIGINT) RETURNS INT")
                .contains("CREATE TRIGGER books_after_insert AFTER INSERT ON books")
                .contains("CREATE TRIGGER books_after_update AFTER UPDATE ON books")
                .contains("CREATE TRIGGER books_after_delete AFTER DELETE ON books")
                .contains("next_book_version(NEW.id)")
                .contains("next_book_version(OLD.id)")
                .contains("NEW.updated_by")
                .contains("CURRENT_USER()");
    }

    @Test
    void updateTrigger_writesAVersionOnlyWhenSomethingChanged() throws IOException {
        assertThat(read(CHANGESET)).contains("IF NOT (NEW.title <=> OLD.title");
    }

    @Test
    void mysqlContainer_allowsTheApplicationUserToCreateFunctionsAndTriggers() throws IOException {
        String compose = Files.readString(Path.of("..", "compose.yaml"), StandardCharsets.UTF_8);

        assertThat(compose).contains("--log-bin-trust-function-creators=1");
    }

    private static String read(String resource) throws IOException {
        return new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8);
    }
}
