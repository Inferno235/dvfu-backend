package app.service;

import app.Main;
import app.exception.ShopException;
import app.model.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        classes = Main.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
class ShopIntegrationTest {

    @Autowired
    private ShopService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "shop_test",
                database,
                "Tests must use shop_test database"
        );

        jdbcTemplate.execute(
                "TRUNCATE TABLE orders, products RESTART IDENTITY"
        );
    }

    @Test
    void shouldSaveProductAndOrder() {
        Product product = createProduct("Phone", 20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        OrderDetails saved = service.orderDetails(order.getId());

        assertEquals(order.getId(), saved.order().getId());
        assertEquals(product.id(), saved.product().id());
        assertEquals("Phone", saved.product().name());
        assertEquals(2, saved.order().getQuantity());

        Integer savedProductId = jdbcTemplate.queryForObject(
                "SELECT product_id FROM orders WHERE id = ?",
                Integer.class,
                order.getId()
        );

        assertEquals(product.id(), savedProductId);
    }

    @Test
    void shouldUpdateOrderProductRelation() {
        Product first = createProduct("Phone", 20);
        Product second = createProduct("Laptop", 30);

        Order order = service.createOrder(
                first.id(),
                2,
                OrderType.RETAIL
        );

        service.updateOrder(
                order.getId(),
                second.id(),
                3,
                OrderType.RETAIL
        );

        OrderDetails updated = service.orderDetails(order.getId());

        assertEquals(second.id(), updated.product().id());
        assertEquals("Laptop", updated.product().name());
        assertEquals(3, updated.order().getQuantity());

        Integer savedProductId = jdbcTemplate.queryForObject(
                "SELECT product_id FROM orders WHERE id = ?",
                Integer.class,
                order.getId()
        );

        assertEquals(second.id(), savedProductId);
    }

    @Test
    void shouldRejectMissingProductReference() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO orders
                        (product_id, quantity, type, status)
                        VALUES (?, ?, ?, ?)
                        """,
                        999,
                        2,
                        "RETAIL",
                        "NEW"
                )
        );

        assertTrue(
                service.orders(null, null, null).isEmpty()
        );
    }

    @Test
    void shouldProtectProductReferencedByOrder() {
        Product product = createProduct("Phone", 20);

        Order order = service.createOrder(
                product.id(),
                2,
                OrderType.RETAIL
        );

        assertThrows(
                ShopException.class,
                () -> service.deleteProduct(product.id())
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        "DELETE FROM products WHERE id = ?",
                        product.id()
                )
        );

        assertNotNull(service.product(product.id()));
        assertNotNull(service.order(order.getId()));
    }

    @Test
    void shouldCheckoutAndSaveBothChanges() {
        Product product = createProduct("Phone", 20);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        service.checkout(order.getId());

        Order savedOrder = service.order(order.getId());
        Product savedProduct = service.product(product.id());

        assertEquals(
                OrderStatus.COMPLETED,
                savedOrder.getStatus()
        );

        assertEquals(
                new BigDecimal("300.00"),
                savedOrder.getTotal()
        );

        assertNotNull(savedOrder.getCompletedAt());

        assertEquals(17, savedProduct.stock());
    }

    @Test
    void shouldNotChangeDataWhenStockIsInsufficient() {
        Product product = createProduct("Phone", 2);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        assertThrows(
                ShopException.class,
                () -> service.checkout(order.getId())
        );

        Product savedProduct = service.product(product.id());
        Order savedOrder = service.order(order.getId());

        assertEquals(2, savedProduct.stock());
        assertEquals(OrderStatus.NEW, savedOrder.getStatus());

        assertNull(savedOrder.getTotal());
        assertNull(savedOrder.getCompletedAt());
    }

    @Test
    void shouldRollbackAllChangesAfterFailure() {
        Product product = createProduct("Phone", 20);

        Order order = service.createOrder(
                product.id(),
                3,
                OrderType.RETAIL
        );

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        assertThrows(
                ForcedFailure.class,
                () -> transaction.executeWithoutResult(status -> {

                    service.checkout(order.getId());

                    entityManager.flush();

                    Integer stock = jdbcTemplate.queryForObject(
                            "SELECT stock FROM products WHERE id = ?",
                            Integer.class,
                            product.id()
                    );

                    String orderStatus = jdbcTemplate.queryForObject(
                            "SELECT status FROM orders WHERE id = ?",
                            String.class,
                            order.getId()
                    );

                    assertEquals(17, stock);
                    assertEquals("COMPLETED", orderStatus);

                    throw new ForcedFailure();
                })
        );

        Product savedProduct = service.product(product.id());
        Order savedOrder = service.order(order.getId());

        assertEquals(20, savedProduct.stock());
        assertEquals(OrderStatus.NEW, savedOrder.getStatus());

        assertNull(savedOrder.getTotal());
        assertNull(savedOrder.getCompletedAt());
    }

    @Test
    void shouldLoadFiftyOrdersWithoutNPlusOne() {
        for (int i = 1; i <= 50; i++) {
            Product product = createProduct(
                    "Product " + i,
                    100
            );

            service.createOrder(
                    product.id(),
                    2,
                    OrderType.RETAIL
            );
        }

        Statistics statistics = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();

        statistics.clear();

        List<OrderDetails> result =
                service.ordersWithProducts(null, null, null);

        assertEquals(50, result.size());

        for (OrderDetails details : result) {
            assertNotNull(details.product());

            assertEquals(
                    details.order().getProductId(),
                    details.product().id()
            );
        }

        assertEquals(
                50L,
                result.stream()
                        .map(details -> details.product().id())
                        .distinct()
                        .count()
        );

        long queryCount = statistics.getPrepareStatementCount();

        System.out.println(
                "Orders loaded: " + result.size()
        );

        System.out.println(
                "SQL statements executed: " + queryCount
        );

        assertEquals(
                1L,
                queryCount,
                "Orders and products must be loaded in one SQL query"
        );
    }

    @Test
    void shouldPreserveDataAfterMigration() {
        String schema = "migration_test_" +
                UUID.randomUUID().toString().replace("-", "");

        jdbcTemplate.execute("CREATE SCHEMA " + schema);

        try {
            Flyway firstVersion = Flyway.configure()
                    .dataSource(jdbcTemplate.getDataSource())
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .target(MigrationVersion.fromVersion("1"))
                    .load();

            firstVersion.migrate();

            assertEquals(
                    "1",
                    firstVersion.info()
                            .current()
                            .getVersion()
                            .getVersion()
            );

            Integer productId = jdbcTemplate.queryForObject(
                    "INSERT INTO " + schema + ".products " +
                            "(name, price, stock) " +
                            "VALUES (?, ?, ?) RETURNING id",
                    Integer.class,
                    "Phone",
                    new BigDecimal("100.00"),
                    20
            );

            Integer orderId = jdbcTemplate.queryForObject(
                    "INSERT INTO " + schema + ".orders " +
                            "(product_id, quantity, type, status) " +
                            "VALUES (?, ?, ?, ?) RETURNING id",
                    Integer.class,
                    productId,
                    2,
                    "RETAIL",
                    "NEW"
            );

            Flyway secondVersion = Flyway.configure()
                    .dataSource(jdbcTemplate.getDataSource())
                    .schemas(schema)
                    .defaultSchema(schema)
                    .locations("classpath:db/migration")
                    .load();

            secondVersion.migrate();

            assertEquals(
                    "2",
                    secondVersion.info()
                            .current()
                            .getVersion()
                            .getVersion()
            );

            String productName = jdbcTemplate.queryForObject(
                    "SELECT name FROM " + schema +
                            ".products WHERE id = ?",
                    String.class,
                    productId
            );

            Integer stock = jdbcTemplate.queryForObject(
                    "SELECT stock FROM " + schema +
                            ".products WHERE id = ?",
                    Integer.class,
                    productId
            );

            Integer savedProductId = jdbcTemplate.queryForObject(
                    "SELECT product_id FROM " + schema +
                            ".orders WHERE id = ?",
                    Integer.class,
                    orderId
            );

            String orderStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM " + schema +
                            ".orders WHERE id = ?",
                    String.class,
                    orderId
            );

            Object completedAt = jdbcTemplate.queryForObject(
                    "SELECT completed_at FROM " + schema +
                            ".orders WHERE id = ?",
                    Object.class,
                    orderId
            );

            assertEquals("Phone", productName);
            assertEquals(20, stock);
            assertEquals(productId, savedProductId);
            assertEquals("NEW", orderStatus);
            assertNull(completedAt);

        } finally {
            jdbcTemplate.execute(
                    "DROP SCHEMA " + schema + " CASCADE"
            );
        }
    }

    private Product createProduct(String name, int stock) {
        return service.createProduct(
                name,
                new BigDecimal("100"),
                stock
        );
    }

    private static class ForcedFailure extends RuntimeException {
    }
}