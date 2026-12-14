package app.service;

import app.model.*;
import app.exception.ShopException;
import app.repository.ProductRepository;
import app.repository.OrderRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static app.exception.ShopException.Kind.*;

class ShopServiceTest {

    private ShopService service;
    private Product product;

    @BeforeEach
    void setUp() {

        service = new ShopService(
                new ProductRepository(),
                new OrderRepository()
        );

        product = service.createProduct(
                "Phone",
                new BigDecimal("100.00"),
                20
        );
    }

    @Test
    void shouldCreateProduct() {

        assertEquals(1, product.id());
        assertEquals("Phone", product.name());
        assertEquals(20, product.stock());

        assertEquals(
                new BigDecimal("100.00"),
                product.price()
        );

        assertEquals(
                product,
                service.product(product.id())
        );
    }

    @Test
    void shouldUpdateProduct() {

        Product updated = service.updateProduct(
                product.id(),
                "New Phone",
                new BigDecimal("200.00"),
                30
        );

        assertEquals(product.id(), updated.id());
        assertEquals("New Phone", updated.name());
        assertEquals(30, updated.stock());

        assertEquals(
                new BigDecimal("200.00"),
                updated.price()
        );

        assertEquals(
                updated,
                service.product(product.id())
        );
    }

    @Test
    void shouldDeleteProduct() {

        service.deleteProduct(product.id());

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.product(product.id())
        );

        assertEquals(MISSING, exception.kind());

        assertTrue(
                service.products(null, null).isEmpty()
        );
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "-100", "-1", "0",
            "1.001", "1000000001"
    })
    void shouldRejectInvalidPrice(String price) {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "Invalid",
                        new BigDecimal(price),
                        10
                )
        );

        assertEquals(INVALID, exception.kind());

        assertEquals(
                1,
                service.products(null, null).size()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0.01", "1000000000"
    })
    void shouldAcceptPriceBoundaries(String price) {

        Product created = service.createProduct(
                "Cable",
                new BigDecimal(price),
                0
        );

        assertEquals(
                new BigDecimal(price),
                created.price()
        );
    }


    @Test
    void shouldRejectNegativeStock() {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        "Cable",
                        BigDecimal.TEN,
                        -1
                )
        );

        assertEquals(INVALID, exception.kind());
    }


    @Test
    void shouldAllowZeroStock() {

        Product emptyProduct = service.createProduct(
                "Cable",
                BigDecimal.TEN,
                0
        );

        assertEquals(0, emptyProduct.stock());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   "})
    void shouldRejectBlankName(String name) {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createProduct(
                        name,
                        BigDecimal.TEN,
                        10
                )
        );

        assertEquals(INVALID, exception.kind());
    }


    @Test
    void shouldRejectMissingProduct() {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.product(999)
        );

        assertEquals(MISSING, exception.kind());
    }



    @Test
    void shouldCreateRetailOrder() {

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        assertInstanceOf(RetailOrder.class, order);

        assertEquals(OrderStatus.NEW, order.getStatus());
        assertEquals(product.id(), order.getProductId());
        assertEquals(2, order.getQuantity());
        assertNull(order.getTotal());

        assertEquals(
                20,
                service.product(product.id()).stock()
        );
    }



    @ParameterizedTest
    @ValueSource(ints = {1, 9})
    void shouldAcceptRetailBoundaries(int quantity) {

        Order order = service.createOrder(
                product.id(),
                quantity,
                OrderType.RETAIL
        );

        assertEquals(quantity, order.getQuantity());
    }



    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 10, 11})
    void shouldRejectInvalidRetailQuantity(int quantity) {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createOrder(
                        product.id(),
                        quantity,
                        OrderType.RETAIL
                )
        );

        assertEquals(INVALID, exception.kind());

        assertTrue(
                service.orders(null, null, null).isEmpty()
        );
    }



    @Test
    void shouldAcceptWholesaleBoundary() {

        Order order = service.createOrder(
                product.id(),
                10,
                OrderType.WHOLESALE
        );

        assertInstanceOf(WholesaleOrder.class, order);

        assertEquals(10, order.getQuantity());
        assertEquals(OrderStatus.NEW, order.getStatus());
    }



    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, 9})
    void shouldRejectInvalidWholesaleQuantity(
            int quantity
    ) {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createOrder(
                        product.id(),
                        quantity,
                        OrderType.WHOLESALE
                )
        );

        assertEquals(INVALID, exception.kind());
    }



    @Test
    void shouldCheckoutRetailOrder() {

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        Order completed = service.checkout(
                order.getId()
        );

        assertEquals(
                OrderStatus.COMPLETED,
                completed.getStatus()
        );

        assertEquals(
                new BigDecimal("300.00"),
                completed.getTotal()
        );

        assertEquals(
                17,
                service.product(product.id()).stock()
        );
    }



    @Test
    void shouldCheckoutWholesaleOrderWithDiscount() {

        Order order = service.createOrder(
                product.id(),
                10,
                OrderType.WHOLESALE
        );

        Order completed = service.checkout(
                order.getId()
        );

        assertEquals(
                OrderStatus.COMPLETED,
                completed.getStatus()
        );

        assertEquals(
                new BigDecimal("850.00"),
                completed.getTotal()
        );

        assertEquals(
                10,
                service.product(product.id()).stock()
        );
    }



    @Test
    void shouldAllowCheckoutOfAllStock() {

        Order order = service.createOrder(
                product.id(),
                20,
                OrderType.WHOLESALE
        );

        service.checkout(order.getId());

        assertEquals(
                0,
                service.product(product.id()).stock()
        );

        assertEquals(
                OrderStatus.COMPLETED,
                service.order(order.getId()).getStatus()
        );
    }



    @Test
    void shouldRejectCheckoutWithoutEnoughStock() {

        Order order = service.createOrder(
                product.id(),
                21,
                OrderType.WHOLESALE
        );

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.checkout(order.getId())
        );

        assertEquals(CONFLICT, exception.kind());

        // Состояние после ошибки не изменилось
        assertEquals(
                OrderStatus.NEW,
                service.order(order.getId()).getStatus()
        );

        assertNull(
                service.order(order.getId()).getTotal()
        );

        assertEquals(
                20,
                service.product(product.id()).stock()
        );
    }



    @Test
    void shouldRejectRepeatedCheckout() {

        Order order = service.createOrder(
                product.id(),
                5,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.checkout(order.getId())
        );

        assertEquals(CONFLICT, exception.kind());

        // Повторного списания не произошло
        assertEquals(
                15,
                service.product(product.id()).stock()
        );

        assertEquals(
                new BigDecimal("500.00"),
                service.order(order.getId()).getTotal()
        );
    }



    @Test
    void shouldUpdateNewOrder() {

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        Order updated = service.updateOrder(
                order.getId(),
                product.id(),
                10,
                OrderType.WHOLESALE
        );

        assertEquals(order.getId(), updated.getId());
        assertEquals(10, updated.getQuantity());

        assertEquals(
                OrderType.WHOLESALE,
                updated.getType()
        );

        assertEquals(
                OrderStatus.NEW,
                updated.getStatus()
        );

        assertEquals(
                20,
                service.product(product.id()).stock()
        );
    }



    @Test
    void shouldRejectUpdateOfCompletedOrder() {

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.updateOrder(
                        order.getId(),
                        product.id(),
                        3,
                        OrderType.RETAIL
                )
        );

        assertEquals(CONFLICT, exception.kind());

        assertEquals(
                2,
                service.order(order.getId()).getQuantity()
        );
    }



    @Test
    void shouldDeleteNewOrder() {

        Order order = service.createOrder(
                product.id(),
                1,
                OrderType.RETAIL
        );

        service.deleteOrder(order.getId());

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.order(order.getId())
        );

        assertEquals(MISSING, exception.kind());

        assertEquals(
                20,
                service.product(product.id()).stock()
        );
    }



    @Test
    void shouldRejectDeletionOfCompletedOrder() {

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.deleteOrder(order.getId())
        );

        assertEquals(CONFLICT, exception.kind());

        assertEquals(
                OrderStatus.COMPLETED,
                service.order(order.getId()).getStatus()
        );
    }



    @Test
    void shouldRejectDeletionOfProductWithOrders() {

        service.createOrder(
                product.id(),
                1,
                OrderType.RETAIL
        );

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.deleteProduct(product.id())
        );

        assertEquals(CONFLICT, exception.kind());

        assertEquals(
                product,
                service.product(product.id())
        );
    }



    @Test
    void shouldRejectOrderForMissingProduct() {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createOrder(
                        999,
                        1,
                        OrderType.RETAIL
                )
        );

        assertEquals(MISSING, exception.kind());

        assertTrue(
                service.orders(null, null, null).isEmpty()
        );
    }



    @Test
    void shouldRejectNullOrderType() {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.createOrder(
                        product.id(),
                        1,
                        null
                )
        );

        assertEquals(INVALID, exception.kind());
    }



    @Test
    void shouldRejectMissingOrderCheckout() {

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.checkout(999)
        );

        assertEquals(MISSING, exception.kind());
    }



    @Test
    void shouldFilterProducts() {

        Product cable = service.createProduct(
                "Cable",
                BigDecimal.TEN,
                0
        );

        assertEquals(
                product,
                service.products("PHONE", true).getFirst()
        );

        assertEquals(
                cable,
                service.products(null, false).getFirst()
        );

        assertEquals(
                1,
                service.products(null, true).size()
        );

        assertTrue(
                service.products("Unknown", null).isEmpty()
        );
    }


    @Test
    void shouldFilterOrders() {

        Order retail = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        Order wholesale = service.createOrder(
                product.id(),
                10,
                OrderType.WHOLESALE
        );

        service.checkout(retail.getId());

        assertEquals(
                retail.getId(),
                service.orders(
                        OrderType.RETAIL,
                        null,
                        null
                ).getFirst().getId()
        );

        assertEquals(
                wholesale.getId(),
                service.orders(
                        OrderType.WHOLESALE,
                        OrderStatus.NEW,
                        product.id()
                ).getFirst().getId()
        );

        assertEquals(
                1,
                service.orders(
                        null,
                        OrderStatus.COMPLETED,
                        product.id()
                ).size()
        );

        assertEquals(
                2,
                service.orders(
                        null,
                        null,
                        product.id()
                ).size()
        );

        assertTrue(
                service.orders(null, null, 999).isEmpty()
        );
    }

    @Test
    void shouldReturnIndependentOrderCopy() {

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        order.checkout(product.price());

        Order storedOrder = service.order(order.getId());

        assertEquals(
                OrderStatus.NEW,
                storedOrder.getStatus()
        );

        assertNull(storedOrder.getTotal());

        assertEquals(
                20,
                service.product(product.id()).stock()
        );
    }

    @Test
    void shouldRejectCheckoutWithZeroPrice() {

        Product emptyProduct = service.createProduct(
                "Empty product",
                BigDecimal.TEN,
                0
        );

        Order order = service.createOrder(
                emptyProduct.id(),
                1,
                OrderType.RETAIL
        );

        ShopException exception = assertThrows(
                ShopException.class,
                () -> service.order(order.getId())
                        .checkout(BigDecimal.ZERO)
        );

        assertEquals(INVALID, exception.kind());

        assertEquals(
                OrderStatus.NEW,
                service.order(order.getId()).getStatus()
        );

        assertNull(
                service.order(order.getId()).getTotal()
        );

        assertEquals(
                0,
                service.product(emptyProduct.id()).stock()
        );
    }


}