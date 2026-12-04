package com.example.library_system.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AuthorVersionResponse(long revision,
                                    String change,
                                    String changedBy,
                                    LocalDateTime changedAt,
                                    List<String> changedFields,
                                    String firstName,
                                    String lastName,
                                    String country) {
}
