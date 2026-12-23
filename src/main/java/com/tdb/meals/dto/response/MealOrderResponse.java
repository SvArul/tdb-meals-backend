package com.tdb.meals.dto.response;

import com.tdb.meals.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MealOrderResponse(
    Long id,
    String centreId,
    LocalDate mealDate,
    String pilgrimName,
    String pilgrimPhone,
    String diningHall,
    OrderStatus status,
    BigDecimal totalAmount,
    Instant createdAt,
    List<MealOrderItemResponse> items) {}
