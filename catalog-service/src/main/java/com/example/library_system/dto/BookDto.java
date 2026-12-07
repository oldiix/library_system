package com.example.library_system.dto;

import com.example.library_system.aop.Normalizable;
import com.example.library_system.validation.ValidBookCopies;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@ValidBookCopies
public class BookDto implements Normalizable {

    private Long id;

    @NotBlank(message = "Назва книги обов'язкова")
    private String title;

    private String isbn;

    private Integer publicationYear;

    @NotNull(message = "Кількість примірників обов'язкова")
    @Min(value = 0, message = "Кількість примірників не може бути від'ємною")
    private Integer availableCopies;

    @DecimalMin(value = "0.00", message = "Ціна не може бути від'ємною")
    @Digits(integer = 8, fraction = 2, message = "Ціна має містити не більше 2 знаків після коми")
    private BigDecimal price;

    @NotNull(message = "Потрібно вказати id автора")
    private Long authorId;

    private String authorName;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime createdAt;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createdBy;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime updatedAt;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String updatedBy;

    @Override
    public void normalize() {
        title = Normalizable.normalizeText(title);
        isbn = Normalizable.normalizeOptionalText(isbn);
    }
}