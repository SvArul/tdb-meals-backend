package com.tdb.meals.repository;

import com.tdb.meals.entity.MealType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MealTypeRepository extends JpaRepository<MealType, Long> {

  boolean existsByCentreIdAndNameIgnoreCase(String centreId, String name);

  boolean existsByCentreIdAndNameIgnoreCaseAndIdNot(String centreId, String name, Long id);

  Optional<MealType> findByIdAndCentreId(Long id, String centreId);

  List<MealType> findAllByCentreIdOrderByIdAsc(String centreId);

  List<MealType> findAllByCentreIdAndActiveTrueOrderByIdAsc(String centreId);
}
