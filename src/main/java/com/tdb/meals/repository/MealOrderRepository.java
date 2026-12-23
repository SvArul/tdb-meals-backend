package com.tdb.meals.repository;

import com.tdb.meals.entity.MealOrder;
import com.tdb.meals.entity.OrderStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealOrderRepository
    extends JpaRepository<MealOrder, Long>, JpaSpecificationExecutor<MealOrder> {

  @Query(
      """
      SELECT DISTINCT o
      FROM MealOrder o
      LEFT JOIN FETCH o.orderItems i
      LEFT JOIN FETCH i.mealType
      WHERE o.id = :id
      """)
  Optional<MealOrder> findByIdWithItems(@Param("id") Long id);

  @Query(
      """
      SELECT DISTINCT o
      FROM MealOrder o
      LEFT JOIN FETCH o.orderItems i
      LEFT JOIN FETCH i.mealType
      WHERE o.id IN :ids
      """)
  List<MealOrder> findAllByIdInWithItems(@Param("ids") Collection<Long> ids);

  @Query(
      """
      SELECT i.mealType.id, COALESCE(SUM(i.quantity), 0)
      FROM MealOrderItem i
      JOIN i.order o
      WHERE i.mealType.id IN :mealTypeIds
        AND o.mealDate = :mealDate
        AND o.status = :status
      GROUP BY i.mealType.id
      """)
  List<Object[]> sumOrderedQuantitiesByMealTypeAndDate(
      @Param("mealTypeIds") Collection<Long> mealTypeIds,
      @Param("mealDate") LocalDate mealDate,
      @Param("status") OrderStatus status);
}
