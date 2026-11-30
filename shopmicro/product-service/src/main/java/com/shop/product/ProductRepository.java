package com.shop.product;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("""
        select p from Product p
        where (:category is null or p.category = :category)
          and (:q is null or lower(p.name) like lower(concat('%', :q, '%'))
                          or lower(p.description) like lower(concat('%', :q, '%')))
          and (:min is null or p.price >= :min)
          and (:max is null or p.price <= :max)
        """)
    Page<Product> search(@Param("category") String category,
                         @Param("q") String q,
                         @Param("min") BigDecimal min,
                         @Param("max") BigDecimal max,
                         Pageable pageable);

    @Query("select p.category, count(p) from Product p group by p.category order by p.category")
    List<Object[]> categoryCounts();

    /** Atomic stock decrement. Returns 0 rows updated when stock is insufficient. */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("update Product p set p.stock = p.stock - :qty where p.id = :id and p.stock >= :qty")
    int reserve(@Param("id") Long id, @Param("qty") int qty);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("update Product p set p.stock = p.stock + :qty where p.id = :id")
    int release(@Param("id") Long id, @Param("qty") int qty);
}
