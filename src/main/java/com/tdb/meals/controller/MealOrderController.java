package com.tdb.meals.controller;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.service.MealOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
public class MealOrderController {

  private final MealOrderService mealOrderService;

  public MealOrderController(MealOrderService mealOrderService) {
    this.mealOrderService = mealOrderService;
  }

  @PostMapping
  public ResponseEntity<MealOrderResponse> createOrder(
      @Valid @RequestBody CreateMealOrderRequest request) {
    MealOrderResponse response = mealOrderService.createOrder(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @GetMapping("/{orderId}")
  public ResponseEntity<MealOrderResponse> getOrderById(@PathVariable Long orderId) {
    MealOrderResponse response = mealOrderService.getOrderById(orderId);
    return ResponseEntity.ok(response);
  }
}
