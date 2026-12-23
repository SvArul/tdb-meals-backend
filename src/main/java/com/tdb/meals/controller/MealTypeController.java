package com.tdb.meals.controller;

import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.service.MealTypeService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/centres/{centreId}/meal-types")
public class MealTypeController {

  private final MealTypeService mealTypeService;

  public MealTypeController(MealTypeService mealTypeService) {
    this.mealTypeService = mealTypeService;
  }

  @PostMapping
  public ResponseEntity<MealTypeResponse> createMealType(
      @PathVariable String centreId, @Valid @RequestBody CreateMealTypeRequest request) {
    MealTypeResponse response = mealTypeService.createMealType(centreId, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @PutMapping("/{mealTypeId}")
  public ResponseEntity<MealTypeResponse> updateMealType(
      @PathVariable String centreId,
      @PathVariable Long mealTypeId,
      @Valid @RequestBody UpdateMealTypeRequest request) {
    MealTypeResponse response = mealTypeService.updateMealType(centreId, mealTypeId, request);
    return ResponseEntity.ok(response);
  }

  @GetMapping
  public ResponseEntity<List<MealTypeResponse>> listMealTypes(
      @PathVariable String centreId,
      @RequestParam(name = "activeOnly", defaultValue = "false") boolean activeOnly) {
    List<MealTypeResponse> responses = mealTypeService.listMealTypes(centreId, activeOnly);
    return ResponseEntity.ok(responses);
  }

  @GetMapping("/{mealTypeId}")
  public ResponseEntity<MealTypeResponse> getMealType(
      @PathVariable String centreId, @PathVariable Long mealTypeId) {
    MealTypeResponse response = mealTypeService.getMealType(centreId, mealTypeId);
    return ResponseEntity.ok(response);
  }
}
