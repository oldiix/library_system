package com.example.library_system.batch;

public record BookImportRow(long lineNumber,
                            String isbn,
                            String title,
                            String publicationYear,
                            String availableCopies,
                            String authorFirstName,
                            String authorLastName) {

    public static final String[] COLUMNS = {
            "isbn", "title", "publicationYear", "availableCopies", "authorFirstName", "authorLastName"
    };
}
