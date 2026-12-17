package app.service;

import app.entity.ProductEntity;
import app.entity.OrderEntity;

import app.model.*;
import app.model.OrderDetails;

import app.repository.ProductJpaRepository;
import app.repository.OrderJpaRepository;

import app.exception.ShopException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import static app.exception.ShopException.Kind.*;

@Service
@Transactional(readOnly = true)
public class ShopService {

    private final ProductJpaRepository productRepository;
    private final OrderJpaRepository orderRepository;


    public ShopService(
            ProductJpaRepository productRepository,
            OrderJpaRepository orderRepository
    ) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }


    public Product product(int id) {

        return toProduct(
                findProduct(id)
        );
    }


    public Order order(int id) {

        OrderEntity entity = orderRepository
                .findByIdWithProduct(id)
                .orElseThrow(() -> new ShopException(
                        MISSING,
                        "Order not found"
                ));

        return toOrder(entity);
    }


    public List<Product> products(
            String name,
            Boolean inStock
    ) {

        return productRepository
                .findAllByOrderByIdAsc()
                .stream()
                .filter(p -> name == null ||
                        p.getName().toLowerCase(Locale.ROOT)
                                .contains(
                                        name.toLowerCase(Locale.ROOT)
                                ))
                .filter(p -> inStock == null ||
                        (p.getStock() > 0) == inStock)
                .map(this::toProduct)
                .toList();
    }


    public List<Order> orders(
            OrderType type,
            OrderStatus status,
            Integer productId
    ) {

        return orderRepository
                .findAllWithProducts()
                .stream()
                .filter(o -> type == null ||
                        o.getType() == type)
                .filter(o -> status == null ||
                        o.getStatus() == status)
                .filter(o -> productId == null ||
                        o.getProduct().getId().equals(productId))
                .map(this::toOrder)
                .toList();
    }

    public OrderDetails orderDetails(int id) {
        OrderEntity entity = orderRepository
                .findByIdWithProduct(id)
                .orElseThrow(() -> new ShopException(
                        MISSING,
                        "Order not found"
                ));

        return toOrderDetails(entity);
    }

    public List<OrderDetails> ordersWithProducts(
            OrderType type,
            OrderStatus status,
            Integer productId
    ) {
        return orderRepository.findAllWithProducts()
                .stream()
                .filter(o -> type == null ||
                        o.getType() == type)
                .filter(o -> status == null ||
                        o.getStatus() == status)
                .filter(o -> productId == null ||
                        o.getProduct().getId().equals(productId))
                .map(this::toOrderDetails)
                .toList();
    }


    @Transactional
    public Product createProduct(
            String name,
            BigDecimal price,
            int stock
    ) {

        validateProduct(name, price, stock);

        ProductEntity entity = new ProductEntity(
                name,
                price.setScale(2),
                stock
        );

        return toProduct(
                productRepository.save(entity)
        );
    }


    @Transactional
    public Product updateProduct(
            int id,
            String name,
            BigDecimal price,
            int stock
    ) {

        ProductEntity entity = lockProduct(id);

        validateProduct(name, price, stock);

        entity.update(
                name,
                price.setScale(2),
                stock
        );

        return toProduct(entity);
    }


    @Transactional
    public void deleteProduct(int id) {

        ProductEntity entity = lockProduct(id);

        if (orderRepository.existsByProduct_Id(id)) {

            throw new ShopException(
                    CONFLICT,
                    "Product has orders"
            );
        }

        productRepository.delete(entity);
    }


    @Transactional
    public Order createOrder(
            int productId,
            int quantity,
            OrderType type
    ) {

        ProductEntity product = lockProduct(productId);

        Order.create(0, productId, quantity, type);

        OrderEntity entity = new OrderEntity(
                product,
                quantity,
                type
        );

        return toOrder(
                orderRepository.save(entity)
        );
    }


    @Transactional
    public Order updateOrder(
            int id,
            int productId,
            int quantity,
            OrderType type
    ) {

        OrderEntity entity = lockOrder(id);

        requireNew(entity);

        ProductEntity product = lockProduct(productId);

        Order.create(id, productId, quantity, type);

        entity.update(
                product,
                quantity,
                type
        );

        return toOrder(entity);
    }


    @Transactional
    public void deleteOrder(int id) {

        OrderEntity entity = lockOrder(id);

        requireNew(entity);

        orderRepository.delete(entity);
    }


    @Transactional
    public Order checkout(int id) {

        OrderEntity orderEntity = lockOrder(id);

        requireNew(orderEntity);

        ProductEntity productEntity = lockProduct(
                orderEntity.getProduct().getId()
        );

        if (productEntity.getStock() <
                orderEntity.getQuantity()) {

            throw new ShopException(
                    CONFLICT,
                    "Not enough stock"
            );
        }

        Order order = toOrder(orderEntity);

        order.checkout(productEntity.getPrice());

        productEntity.setStock(
                productEntity.getStock()
                        - order.getQuantity()
        );

        orderEntity.complete(
                order.getTotal(),
                order.getCompletedAt()
        );

        return toOrder(orderEntity);
    }

    private ProductEntity findProduct(int id) {

        return productRepository.findById(id)
                .orElseThrow(() -> new ShopException(
                        MISSING,
                        "Product not found"
                ));
    }


    private ProductEntity lockProduct(int id) {

        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ShopException(
                        MISSING,
                        "Product not found"
                ));
    }


    private OrderEntity lockOrder(int id) {

        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ShopException(
                        MISSING,
                        "Order not found"
                ));
    }


    private void validateProduct(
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
    }


    private void requireNew(OrderEntity entity) {

        if (entity.getStatus() != OrderStatus.NEW) {

            throw new ShopException(
                    CONFLICT,
                    "Completed order is immutable"
            );
        }
    }


    private Product toProduct(ProductEntity entity) {

        return new Product(
                entity.getId(),
                entity.getName(),
                entity.getPrice(),
                entity.getStock()
        );
    }


    private Order toOrder(OrderEntity entity) {

        return Order.restore(
                entity.getId(),
                entity.getProduct().getId(),
                entity.getQuantity(),
                entity.getType(),
                entity.getStatus(),
                entity.getTotal(),
                entity.getCompletedAt()
        );
    }

    private OrderDetails toOrderDetails(OrderEntity entity) {
        return new OrderDetails(
                toOrder(entity),
                toProduct(entity.getProduct())
        );
    }
}