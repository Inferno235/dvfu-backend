package app.repository;

import app.model.Product;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ProductRepository {

    private final Map<Integer, Product> products =
            new HashMap<>();

    private int nextId = 1;

    public int nextId() {
        return nextId++;
    }

    public Product findById(int id) {
        return products.get(id);
    }

    public List<Product> findAll() {
        return new ArrayList<>(products.values());
    }

    public Product save(Product product) {
        products.put(product.id(), product);
        return product;
    }

    public void deleteById(int id) {
        products.remove(id);
    }
}