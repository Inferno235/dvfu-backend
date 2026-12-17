package app.model;

public record OrderDetails(
        Order order,
        Product product
) {
}