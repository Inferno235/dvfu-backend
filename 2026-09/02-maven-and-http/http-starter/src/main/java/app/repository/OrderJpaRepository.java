package app.repository;

import app.entity.OrderEntity;
import app.model.OrderType;
import app.model.OrderStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderJpaRepository
        extends JpaRepository<OrderEntity, Integer> {

    @Query("""
            SELECT o
            FROM OrderEntity o
            JOIN FETCH o.product
            WHERE
                (:type IS NULL OR o.type = :type)
                AND
                (:status IS NULL OR o.status = :status)
                AND
                (:productId IS NULL OR o.product.id = :productId)
            ORDER BY o.id
            """)
    List<OrderEntity> findFilteredWithProducts(
            @Param("type") OrderType type,
            @Param("status") OrderStatus status,
            @Param("productId") Integer productId
    );


    @Query("""
            SELECT o
            FROM OrderEntity o
            JOIN FETCH o.product
            WHERE o.id = :id
            """)
    Optional<OrderEntity> findByIdWithProduct(
            @Param("id") int id
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM OrderEntity o
            WHERE o.id = :id
            """)
    Optional<OrderEntity> findByIdForUpdate(
            @Param("id") int id
    );


    boolean existsByProduct_Id(int productId);
}