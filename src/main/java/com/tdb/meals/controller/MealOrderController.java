package com.tdb.meals.controller;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.dto.response.PagedResponse;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.service.MealOrderService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

  @PostMapping("/{orderId}/cancel")
  public ResponseEntity<MealOrderResponse> cancelOrder(@PathVariable Long orderId) {
    MealOrderResponse response = mealOrderService.cancelOrder(orderId);
    return ResponseEntity.ok(response);
  }

  @GetMapping
  public ResponseEntity<PagedResponse<MealOrderResponse>> searchOrders(
      @RequestParam String centreId,
      @RequestParam(required = false) LocalDate mealDate,
      @RequestParam(required = false) OrderStatus status,
      @RequestParam(required = false) String pilgrimPhone,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    PagedResponse<MealOrderResponse> response =
        mealOrderService.searchOrders(centreId, mealDate, status, pilgrimPhone, page, size);
    return ResponseEntity.ok(response);
  }
}
