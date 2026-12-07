package com.example.library_system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderLineRequest(
        @NotNull(message = "Потрібно вказати id книги")
        Long bookId,
        @NotNull(message = "Потрібно вказати кількість")
        @Min(value = 1, message = "Кількість має бути не менше 1")
        @Max(value = 100, message = "Кількість має бути не більше 100")
        Integer quantity) {
}
