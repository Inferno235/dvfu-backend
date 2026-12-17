package app.repository;

import app.entity.OrderEntity;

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
            ORDER BY o.id
            """)
    List<OrderEntity> findAllWithProducts();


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