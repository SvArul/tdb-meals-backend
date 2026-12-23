package com.tdb.meals.dto.response;

import java.math.BigDecimal;

public record MealOrderItemResponse(
    Long mealTypeId,
    String mealTypeName,
    BigDecimal unitPrice,
    Integer quantity,
    BigDecimal lineTotal) {}
