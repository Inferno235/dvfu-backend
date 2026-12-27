package app.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

import jakarta.validation.constraints.Pattern;

public record ProductRequest(

        @NotBlank
        @Size(max = 200)
        @Pattern(
                regexp = "[^\\x00]*",
                message = "Name must not contain NUL characters"
        )
        String name,

        @NotNull
        @Positive
        @DecimalMax("1000000000")
        @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @NotNull
        @PositiveOrZero
        Integer stock

) {
}