package app.service;

import app.entity.OrderEntity;
import app.entity.ProductEntity;
import app.exception.ShopException;
import app.model.*;
import app.repository.OrderJpaRepository;
import app.repository.ProductJpaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShopServiceTest {

    private ShopService service;

    private ProductJpaRepository productRepository;
    private OrderJpaRepository orderRepository;

    private Map<Integer, ProductEntity> products;
    private Map<Integer, OrderEntity> orders;

    private int nextProductId;
    private int nextOrderId;

    @BeforeEach
    void setUp() {
        products = new LinkedHashMap<>();
        orders = new LinkedHashMap<>();

        nextProductId = 1;
        nextOrderId = 1;

        productRepository = mock(ProductJpaRepository.class);
        orderRepository = mock(OrderJpaRepository.class);

        when(productRepository.save(any(ProductEntity.class)))
                .thenAnswer(invocation -> {
                    ProductEntity entity = invocation.getArgument(0);

                    if (entity.getId() == null) {
                        ReflectionTestUtils.setField(
                                entity, "id", nextProductId++
                        );
                    }

                    products.put(entity.getId(), entity);

                    return entity;
                });

        when(productRepository.findById(anyInt()))
                .thenAnswer(invocation ->
                        Optional.ofNullable(products.get(
                                invocation.<Integer>getArgument(0)
                        ))
                );

        when(productRepository.findByIdForUpdate(anyInt()))
                .thenAnswer(invocation ->
                        Optional.ofNullable(products.get(
                                invocation.<Integer>getArgument(0)
                        ))
                );

        when(productRepository.findFiltered(
                nullable(String.class),
                nullable(Boolean.class)
        )).thenAnswer(invocation -> {
            String name = invocation.getArgument(0);
            Boolean inStock = invocation.getArgument(1);

            return products.values().stream()
                    .filter(p -> name == null ||
                            p.getName().toLowerCase(Locale.ROOT)
                                    .contains(name.toLowerCase(Locale.ROOT)))
                    .filter(p -> inStock == null ||
                            (p.getStock() > 0) == inStock)
                    .sorted(Comparator.comparingInt(ProductEntity::getId))
                    .toList();
        });

        doAnswer(invocation -> {
            ProductEntity entity = invocation.getArgument(0);
            products.remove(entity.getId());
            return null;
        }).when(productRepository).delete(any(ProductEntity.class));

        when(orderRepository.save(any(OrderEntity.class)))
                .thenAnswer(invocation -> {
                    OrderEntity entity = invocation.getArgument(0);

                    if (entity.getId() == null) {
                        ReflectionTestUtils.setField(
                                entity, "id", nextOrderId++
                        );
                    }

                    orders.put(entity.getId(), entity);

                    return entity;
                });

        when(orderRepository.findByIdWithProduct(anyInt()))
                .thenAnswer(invocation ->
                        Optional.ofNullable(orders.get(
                                invocation.<Integer>getArgument(0)
                        ))
                );

        when(orderRepository.findByIdForUpdate(anyInt()))
                .thenAnswer(invocation ->
                        Optional.ofNullable(orders.get(
                                invocation.<Integer>getArgument(0)
                        ))
                );

        when(orderRepository.findFilteredWithProducts(
                nullable(OrderType.class),
                nullable(OrderStatus.class),
                nullable(Integer.class)
        )).thenAnswer(invocation -> {
            OrderType type = invocation.getArgument(0);
            OrderStatus status = invocation.getArgument(1);
            Integer productId = invocation.getArgument(2);

            return orders.values().stream()
                    .filter(o -> type == null ||
                            o.getType() == type)
                    .filter(o -> status == null ||
                            o.getStatus() == status)
                    .filter(o -> productId == null ||
                            o.getProduct().getId().equals(productId))
                    .sorted(Comparator.comparingInt(OrderEntity::getId))
                    .toList();
        });

        when(orderRepository.existsByProduct_Id(anyInt()))
                .thenAnswer(invocation -> {
                    int productId = invocation.getArgument(0);

                    return orders.values().stream()
                            .anyMatch(o ->
                                    o.getProduct().getId() == productId
                            );
                });

        doAnswer(invocation -> {
            OrderEntity entity = invocation.getArgument(0);
            orders.remove(entity.getId());
            return null;
        }).when(orderRepository).delete(any(OrderEntity.class));

        service = new ShopService(
                productRepository,
                orderRepository
        );
    }

    @Test
    void shouldCreateProduct() {
        Product product = createProduct(20);

        assertEquals(1, product.id());
        assertEquals("Phone", product.name());
        assertEquals(20, product.stock());

        assertEquals(
                0,
                new BigDecimal("100").compareTo(product.price())
        );
    }

    @Test
    void shouldFindProduct() {
        Product product = createProduct(20);

        assertEquals(product, service.product(product.id()));
    }

    @Test
    void shouldUpdateProduct() {
        Product product = createProduct(20);

        service.updateProduct(
                product.id(),
                "Laptop",
                new BigDecimal("500"),
                10
        );

        Product updated = service.product(product.id());

        assertEquals("Laptop", updated.name());
        assertEquals(10, updated.stock());

        assertEquals(
                0,
                new BigDecimal("500").compareTo(updated.price())
        );
    }

    @Test
    void shouldDeleteProduct() {
        Product product = createProduct(20);

        service.deleteProduct(product.id());

        assertThrows(
                ShopException.class,
                () -> service.product(product.id())
        );
    }

    @Test
    void shouldRejectInvalidProduct() {
        assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "",
                        new BigDecimal("100"),
                        10
                )
        );

        assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "Phone",
                        BigDecimal.ZERO,
                        10
                )
        );

        assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "Phone",
                        new BigDecimal("100"),
                        -1
                )
        );

        assertTrue(products.isEmpty());
    }

    @Test
    void shouldAcceptZeroStock() {
        Product product = createProduct(0);

        assertEquals(0, product.stock());
    }

    @Test
    void shouldFilterProducts() {
        createProduct(20);

        service.createProduct(
                "Cable",
                new BigDecimal("5"),
                0
        );

        assertEquals(2, service.products(null, null).size());
        assertEquals(1, service.products("phone", null).size());
        assertEquals(1, service.products(null, true).size());
        assertEquals(1, service.products(null, false).size());
        assertEquals(1, service.products("PHONE", true).size());
        assertTrue(service.products("UNKNOWN", null).isEmpty());
    }

    @Test
    void shouldCreateRetailOrder() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        assertEquals(product.id(), order.getProductId());
        assertEquals(2, order.getQuantity());
        assertEquals(OrderType.RETAIL, order.getType());
        assertEquals(OrderStatus.NEW, order.getStatus());
        assertNull(order.getTotal());
        assertNull(order.getCompletedAt());

        assertEquals(20, service.product(product.id()).stock());
    }

    @Test
    void shouldFindOrder() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        Order found = service.order(order.getId());

        assertEquals(order.getId(), found.getId());
        assertEquals(order.getQuantity(), found.getQuantity());
        assertEquals(order.getStatus(), found.getStatus());
    }

    @Test
    void shouldUpdateOrder() {
        Product first = createProduct(20);

        Product second = service.createProduct(
                "Laptop",
                new BigDecimal("500"),
                30
        );

        Order order = service.createOrder(
                first.id(),
                2,
                OrderType.RETAIL
        );

        service.updateOrder(
                order.getId(),
                second.id(),
                10,
                OrderType.WHOLESALE
        );

        Order updated = service.order(order.getId());

        assertEquals(second.id(), updated.getProductId());
        assertEquals(10, updated.getQuantity());
        assertEquals(OrderType.WHOLESALE, updated.getType());
        assertEquals(OrderStatus.NEW, updated.getStatus());
    }

    @Test
    void shouldDeleteNewOrder() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        service.deleteOrder(order.getId());

        assertThrows(
                ShopException.class,
                () -> service.order(order.getId())
        );

        assertEquals(20, service.product(product.id()).stock());
    }

    @Test
    void shouldCheckRetailQuantityBoundaries() {
        Product product = createProduct(30);

        assertDoesNotThrow(() ->
                service.createOrder(
                        product.id(), 1, OrderType.RETAIL
                )
        );

        assertDoesNotThrow(() ->
                service.createOrder(
                        product.id(), 9, OrderType.RETAIL
                )
        );

        assertThrows(ShopException.class, () ->
                service.createOrder(
                        product.id(), 0, OrderType.RETAIL
                )
        );

        assertThrows(ShopException.class, () ->
                service.createOrder(
                        product.id(), 10, OrderType.RETAIL
                )
        );
    }

    @Test
    void shouldCheckWholesaleQuantityBoundaries() {
        Product product = createProduct(30);

        assertDoesNotThrow(() ->
                service.createOrder(
                        product.id(), 10, OrderType.WHOLESALE
                )
        );

        assertThrows(ShopException.class, () ->
                service.createOrder(
                        product.id(), 9, OrderType.WHOLESALE
                )
        );
    }

    @Test
    void shouldRejectOrderForMissingProduct() {
        assertThrows(
                ShopException.class,
                () -> service.createOrder(
                        999,
                        2,
                        OrderType.RETAIL
                )
        );

        assertTrue(orders.isEmpty());
    }

    @Test
    void shouldRejectDeletingProductWithOrders() {
        Product product = createProduct(20);

        service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        assertThrows(
                ShopException.class,
                () -> service.deleteProduct(product.id())
        );

        assertNotNull(service.product(product.id()));
    }

    @Test
    void shouldCheckoutRetailOrder() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        Order completed = service.checkout(order.getId());

        assertEquals(
                OrderStatus.COMPLETED,
                completed.getStatus()
        );

        assertEquals(
                new BigDecimal("300.00"),
                completed.getTotal()
        );

        assertNotNull(completed.getCompletedAt());

        assertEquals(
                17,
                service.product(product.id()).stock()
        );

        assertEquals(
                OrderStatus.COMPLETED,
                service.order(order.getId()).getStatus()
        );
    }

    @Test
    void shouldCheckoutWholesaleOrderWithDiscount() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                10,
                OrderType.WHOLESALE
        );

        Order completed = service.checkout(order.getId());

        assertEquals(
                new BigDecimal("850.00"),
                completed.getTotal()
        );

        assertEquals(
                OrderStatus.COMPLETED,
                completed.getStatus()
        );

        assertEquals(
                10,
                service.product(product.id()).stock()
        );
    }

    @Test
    void shouldCheckoutWithExactStock() {
        Product product = createProduct(3);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        assertEquals(
                0,
                service.product(product.id()).stock()
        );
    }

    @Test
    void shouldRejectCheckoutWithoutEnoughStock() {
        Product product = createProduct(2);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        assertThrows(
                ShopException.class,
                () -> service.checkout(order.getId())
        );

        assertEquals(
                2,
                service.product(product.id()).stock()
        );

        Order unchanged = service.order(order.getId());

        assertEquals(OrderStatus.NEW, unchanged.getStatus());
        assertNull(unchanged.getTotal());
        assertNull(unchanged.getCompletedAt());
    }

    @Test
    void shouldRejectChangesToCompletedOrder() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        assertThrows(
                ShopException.class,
                () -> service.checkout(order.getId())
        );

        assertThrows(
                ShopException.class,
                () -> service.updateOrder(
                        order.getId(),
                        product.id(),
                        3,
                        OrderType.RETAIL
                )
        );

        assertThrows(
                ShopException.class,
                () -> service.deleteOrder(order.getId())
        );

        assertEquals(18, service.product(product.id()).stock());
    }

    @Test
    void shouldFilterOrders() {
        Product first = createProduct(30);
        Product second = createProduct(30);

        Order retail = service.createOrder(
                first.id(),
                2,
                OrderType.RETAIL
        );

        service.createOrder(
                second.id(),
                10,
                OrderType.WHOLESALE
        );

        service.checkout(retail.getId());

        assertEquals(
                2,
                service.orders(null, null, null).size()
        );

        assertEquals(
                1,
                service.orders(OrderType.RETAIL, null, null).size()
        );

        assertEquals(
                1,
                service.orders(null, OrderStatus.COMPLETED, null).size()
        );

        assertEquals(
                1,
                service.orders(null, null, second.id()).size()
        );
    }

    @Test
    void shouldReturnOrderWithProduct() {
        Product product = createProduct(20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        OrderDetails details = service.orderDetails(order.getId());

        assertEquals(order.getId(), details.order().getId());
        assertEquals(product, details.product());
    }

    @Test
    void shouldReturnOrdersWithProducts() {
        Product product = createProduct(20);

        service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        List<OrderDetails> result =
                service.ordersWithProducts(null, null, null);

        assertEquals(1, result.size());
        assertEquals(product, result.getFirst().product());

        verify(orderRepository, times(1))
                .findFilteredWithProducts(null, null, null);
    }

    @Test
    void shouldRejectProductNameWithNullCharacter() {
        assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "a\0b",
                        BigDecimal.ONE,
                        2
                )
        );

        assertTrue(service.products(null, null).isEmpty());
    }


    @Test
    void shouldRejectInvalidCheckoutPrice() {
        Order order = Order.create(
                1, 1, 2, OrderType.RETAIL
        );

        assertThrows(
                ShopException.class,
                () -> order.checkout(BigDecimal.ZERO)
        );

        assertEquals(OrderStatus.NEW, order.getStatus());
        assertNull(order.getTotal());
        assertNull(order.getCompletedAt());
    }

    private Product createProduct(int stock) {
        return service.createProduct(
                "Phone",
                new BigDecimal("100"),
                stock
        );
    }
}