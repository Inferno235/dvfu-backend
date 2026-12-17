package app.entity;

import app.model.OrderType;
import app.model.OrderStatus;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private ProductEntity product;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.NEW;

    @Column(precision = 21, scale = 2)
    private BigDecimal total;

    @Column(name = "completed_at")
    private Instant completedAt;


    protected OrderEntity() {
    }


    public OrderEntity(
            ProductEntity product,
            int quantity,
            OrderType type
    ) {
        this.product = product;
        this.quantity = quantity;
        this.type = type;
    }


    public Integer getId() {
        return id;
    }

    public ProductEntity getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public OrderType getType() {
        return type;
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


    public void update(
            ProductEntity product,
            int quantity,
            OrderType type
    ) {
        this.product = product;
        this.quantity = quantity;
        this.type = type;
    }


    public void complete(
            BigDecimal total,
            Instant completedAt
    ) {
        this.total = total;
        this.completedAt = completedAt;
        this.status = OrderStatus.COMPLETED;
    }
}