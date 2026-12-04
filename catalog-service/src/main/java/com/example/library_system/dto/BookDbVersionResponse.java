package com.example.library_system.dto;

import java.time.LocalDateTime;

public record BookDbVersionResponse(int versionNo,
                                    String operation,
                                    String title,
                                    String isbn,
                                    Integer publicationYear,
                                    Integer availableCopies,
                                    Long authorId,
                                    String changedBy,
                                    String dbUser,
                                    LocalDateTime changedAt) {
}
