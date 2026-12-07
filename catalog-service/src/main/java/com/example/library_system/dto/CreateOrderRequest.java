package com.example.library_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOrderRequest(
        @NotEmpty(message = "Замовлення має містити хоча б один рядок")
        @Size(max = 20, message = "В одному замовленні не більше 20 рядків")
        List<@Valid OrderLineRequest> lines) {
}
