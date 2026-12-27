package app.repository;

import app.entity.ProductEntity;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductJpaRepository
        extends JpaRepository<ProductEntity, Integer> {

    @Query("""
        SELECT p FROM ProductEntity p
        WHERE
            (:name IS NULL OR
                LOCATE(LOWER(:name), LOWER(p.name)) > 0)
            AND
            (:inStock IS NULL
                OR (:inStock = true AND p.stock > 0)
                OR (:inStock = false AND p.stock = 0))
        ORDER BY p.id
        """)
    List<ProductEntity> findFiltered(
            @Param("name") String name,
            @Param("inStock") Boolean inStock
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM ProductEntity p
            WHERE p.id = :id
            """)
    Optional<ProductEntity> findByIdForUpdate(
            @Param("id") int id
    );
}