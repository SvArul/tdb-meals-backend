package com.tdb.meals.repository;

import com.tdb.meals.entity.MealType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealTypeRepository extends JpaRepository<MealType, Long> {

  boolean existsByCentreIdAndNameIgnoreCase(String centreId, String name);

  boolean existsByCentreIdAndNameIgnoreCaseAndIdNot(String centreId, String name, Long id);

  Optional<MealType> findByIdAndCentreId(Long id, String centreId);

  List<MealType> findAllByCentreIdOrderByIdAsc(String centreId);

  List<MealType> findAllByCentreIdAndActiveTrueOrderByIdAsc(String centreId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT m FROM MealType m WHERE m.id IN :ids ORDER BY m.id ASC")
  List<MealType> findAllByIdInForUpdate(@Param("ids") Collection<Long> ids);
}
