package app.dto;

import app.model.Order;
import app.model.OrderStatus;
import app.model.OrderType;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        int id,
        int productId,
        int quantity,
        OrderType type,
        OrderStatus status,
        BigDecimal total,
        Instant completedAt
) {

    public static OrderResponse from(Order order) {

        return new OrderResponse(
                order.getId(),
                order.getProductId(),
                order.getQuantity(),
                order.getType(),
                order.getStatus(),
                order.getTotal(),
                order.getCompletedAt()
        );
    }
}