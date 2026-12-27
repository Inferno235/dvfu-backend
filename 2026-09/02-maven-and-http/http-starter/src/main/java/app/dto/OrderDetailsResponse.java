package app.dto;

import app.model.Order;
import app.model.OrderDetails;
import app.model.OrderStatus;
import app.model.OrderType;
import app.model.Product;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderDetailsResponse(
        int id,
        int productId,
        int quantity,
        OrderType type,
        OrderStatus status,
        BigDecimal total,
        Instant completedAt,
        Product product
) {
    public static OrderDetailsResponse from(
            OrderDetails details
    ) {
        Order order = details.order();

        return new OrderDetailsResponse(
                order.getId(),
                order.getProductId(),
                order.getQuantity(),
                order.getType(),
                order.getStatus(),
                order.getTotal(),
                order.getCompletedAt(),
                details.product()
        );
    }
}