package app.model;

import app.exception.ShopException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import static app.exception.ShopException.Kind.*;

public abstract class Order {

    private final int id;
    private final int productId;
    private final int quantity;

    private OrderStatus status = OrderStatus.NEW;

    private BigDecimal total;
    private Instant completedAt;


    protected Order(int id, int productId, int quantity) {
        this.id = id;
        this.productId = productId;
        this.quantity = quantity;
    }


    public int getId() {
        return id;
    }

    public int getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }


    public abstract OrderType getType();

    public abstract void validateQuantity();

    protected abstract BigDecimal multiplier();


    public static Order create(
            int id,
            int productId,
            int quantity,
            OrderType type
    ) {

        if (type == null) {
            throw new ShopException(
                    INVALID,
                    "Type required"
            );
        }

        Order order = switch (type) {

            case RETAIL ->
                    new RetailOrder(id, productId, quantity);

            case WHOLESALE ->
                    new WholesaleOrder(id, productId, quantity);
        };

        order.validateQuantity();

        return order;
    }


    public static Order restore(
            int id,
            int productId,
            int quantity,
            OrderType type,
            OrderStatus status,
            BigDecimal total,
            Instant completedAt
    ) {

        Order order = create(
                id,
                productId,
                quantity,
                type
        );

        order.status = status;
        order.total = total;
        order.completedAt = completedAt;

        return order;
    }


    public void checkout(BigDecimal price) {

        if (status != OrderStatus.NEW) {
            throw new ShopException(
                    CONFLICT,
                    "Order already completed"
            );
        }

        if (price == null || price.signum() <= 0) {
            throw new ShopException(
                    INVALID,
                    "Price must be positive"
            );
        }

        validateQuantity();

        total = price
                .multiply(BigDecimal.valueOf(quantity))
                .multiply(multiplier())
                .setScale(2, RoundingMode.HALF_UP);

        completedAt = Instant.now();

        status = OrderStatus.COMPLETED;
    }


    public Order copy() {

        return restore(
                id,
                productId,
                quantity,
                getType(),
                status,
                total,
                completedAt
        );
    }
}