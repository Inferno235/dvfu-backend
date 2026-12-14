package app.service;

import app.model.*;
import app.exception.ShopException;
import app.repository.ProductRepository;
import app.repository.OrderRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static app.exception.ShopException.Kind.*;

@Service
public class ShopService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public ShopService(
            ProductRepository productRepository,
            OrderRepository orderRepository
    ) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }


    public synchronized Product product(int id) {

        Product product = productRepository.findById(id);

        if (product == null) {
            throw new ShopException(
                    MISSING,
                    "Product not found"
            );
        }

        return product;
    }


    public synchronized Order order(int id) {

        Order order = orderRepository.findById(id);

        if (order == null) {
            throw new ShopException(
                    MISSING,
                    "Order not found"
            );
        }

        return order.copy();
    }


    public synchronized List<Product> products(
            String name,
            Boolean inStock
    ) {

        return productRepository.findAll().stream()
                .filter(p -> name == null ||
                        p.name().toLowerCase(Locale.ROOT)
                                .contains(name.toLowerCase(Locale.ROOT)))
                .filter(p -> inStock == null ||
                        (p.stock() > 0) == inStock)
                .sorted(Comparator.comparingInt(Product::id))
                .toList();
    }


    public synchronized List<Order> orders(
            OrderType type,
            OrderStatus status,
            Integer productId
    ) {

        return orderRepository.findAll().stream()
                .filter(o -> type == null ||
                        o.getType() == type)
                .filter(o -> status == null ||
                        o.getStatus() == status)
                .filter(o -> productId == null ||
                        o.getProductId() == productId)
                .sorted(Comparator.comparingInt(Order::getId))
                .map(Order::copy)
                .toList();
    }


    private Product saveProduct(
            int id,
            String name,
            BigDecimal price,
            int stock
    ) {

        if (name == null ||
                name.isBlank() ||
                name.length() > 200 ||
                price == null ||
                price.signum() <= 0 ||
                price.scale() > 2 ||
                price.compareTo(
                        new BigDecimal("1000000000")
                ) > 0 ||
                stock < 0) {

            throw new ShopException(
                    INVALID,
                    "Invalid product fields"
            );
        }

        Product product = new Product(
                id,
                name,
                price,
                stock
        );

        return productRepository.save(product);
    }


    public synchronized Product createProduct(
            String name,
            BigDecimal price,
            int stock
    ) {

        return saveProduct(
                productRepository.nextId(),
                name,
                price,
                stock
        );
    }


    public synchronized Product updateProduct(
            int id,
            String name,
            BigDecimal price,
            int stock
    ) {

        product(id);

        return saveProduct(id, name, price, stock);
    }


    public synchronized void deleteProduct(int id) {

        product(id);

        if (orderRepository.existsByProductId(id)) {
            throw new ShopException(
                    CONFLICT,
                    "Product has orders"
            );
        }

        productRepository.deleteById(id);
    }


    private Order saveOrder(
            int id,
            int productId,
            int quantity,
            OrderType type
    ) {

        product(productId);

        if (type == null) {
            throw new ShopException(
                    INVALID,
                    "Type required"
            );
        }

        Order order = switch (type) {

            case RETAIL ->
                    new RetailOrder(
                            id,
                            productId,
                            quantity
                    );

            case WHOLESALE ->
                    new WholesaleOrder(
                            id,
                            productId,
                            quantity
                    );
        };

        order.validateQuantity();

        orderRepository.save(order);

        return order.copy();
    }


    public synchronized Order createOrder(
            int productId,
            int quantity,
            OrderType type
    ) {

        return saveOrder(
                orderRepository.nextId(),
                productId,
                quantity,
                type
        );
    }


    private void requireNew(Order order) {

        if (order.getStatus() != OrderStatus.NEW) {
            throw new ShopException(
                    CONFLICT,
                    "Completed order is immutable"
            );
        }
    }


    public synchronized Order updateOrder(
            int id,
            int productId,
            int quantity,
            OrderType type
    ) {

        requireNew(order(id));

        return saveOrder(
                id,
                productId,
                quantity,
                type
        );
    }


    public synchronized void deleteOrder(int id) {

        requireNew(order(id));

        orderRepository.deleteById(id);
    }


    public synchronized Order checkout(int id) {

        Order order = order(id);

        requireNew(order);

        Product product = product(order.getProductId());

        if (product.stock() < order.getQuantity()) {

            throw new ShopException(
                    CONFLICT,
                    "Not enough stock"
            );
        }

        order.checkout(product.price());

        Product updatedProduct = new Product(
                product.id(),
                product.name(),
                product.price(),
                product.stock() - order.getQuantity()
        );

        productRepository.save(updatedProduct);
        orderRepository.save(order);

        return order.copy();
    }
}