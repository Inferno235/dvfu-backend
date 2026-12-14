package app.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import app.exception.ShopException;

import static app.exception.ShopException.Kind.*;

public abstract class Order {

    private final int id;
    private final int productId;
    private final int quantity;

    private OrderStatus status = OrderStatus.NEW;
    private BigDecimal total;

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

    public abstract OrderType getType();

    public abstract void validateQuantity();

    protected abstract BigDecimal multiplier();

    public void checkout(BigDecimal price) {
        if (status != OrderStatus.NEW) {
            throw new ShopException(
                    CONFLICT, "Order already completed"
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

        status = OrderStatus.COMPLETED;
    }

    public Order copy() {

        Order copy = switch (getType()) {
            case RETAIL ->
                    new RetailOrder(id, productId, quantity);

            case WHOLESALE ->
                    new WholesaleOrder(id, productId, quantity);
        };

        copy.status = this.status;
        copy.total = this.total;

        return copy;
    }
}