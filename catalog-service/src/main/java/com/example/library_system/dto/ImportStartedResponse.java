package com.example.library_system.dto;

public record ImportStartedResponse(Long executionId,
                                    String fileName,
                                    String status,
                                    boolean forced,
                                    String statusUrl) {
}
