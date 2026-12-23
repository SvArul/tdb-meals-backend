package com.tdb.meals.repository;

import com.tdb.meals.entity.MealOrder;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealOrderRepository extends JpaRepository<MealOrder, Long> {

  @Query(
      """
            SELECT DISTINCT o
            FROM MealOrder o
            LEFT JOIN FETCH o.orderItems i
            LEFT JOIN FETCH i.mealType
            WHERE o.id = :id
            """)
  Optional<MealOrder> findByIdWithItems(@Param("id") Long id);
}
