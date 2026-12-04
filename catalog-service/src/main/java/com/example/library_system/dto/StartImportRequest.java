package com.example.library_system.dto;

import jakarta.validation.constraints.NotBlank;

public record StartImportRequest(@NotBlank(message = "Потрібно вказати fileName") String fileName) {
}
