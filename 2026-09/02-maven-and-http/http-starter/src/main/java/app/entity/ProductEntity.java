package app.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;


    protected ProductEntity() {
    }


    public ProductEntity(
            String name,
            BigDecimal price,
            int stock
    ) {
        this.name = name;
        this.price = price;
        this.stock = stock;
    }


    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }


    public void update(
            String name,
            BigDecimal price,
            int stock
    ) {
        this.name = name;
        this.price = price;
        this.stock = stock;
    }


    public void setStock(int stock) {
        this.stock = stock;
    }
}