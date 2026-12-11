package app.repository;

import app.model.Order;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class OrderRepository {

    private final Map<Integer, Order> orders =
            new HashMap<>();

    private int nextId = 1;

    public int nextId() {
        return nextId++;
    }

    public Order findById(int id) {
        return orders.get(id);
    }

    public List<Order> findAll() {
        return new ArrayList<>(orders.values());
    }

    public Order save(Order order) {
        orders.put(order.getId(), order);
        return order;
    }

    public void deleteById(int id) {
        orders.remove(id);
    }

    public boolean existsByProductId(int productId) {
        return orders.values().stream()
                .anyMatch(order ->
                        order.getProductId() == productId);
    }
}