package app.dto;

import app.model.OrderType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderRequest(

        @NotNull
        @Positive
        Integer productId,

        @NotNull
        @Positive
        Integer quantity,

        @NotNull
        OrderType type

) {
}