package com.example.library_system.dto;

import java.time.LocalDateTime;
import java.util.List;

public record BookVersionResponse(long revision,
                                  String change,
                                  String changedBy,
                                  LocalDateTime changedAt,
                                  List<String> changedFields,
                                  String title,
                                  String isbn,
                                  Integer publicationYear,
                                  Long authorId) {
}
