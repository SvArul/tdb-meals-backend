package com.tdb.meals.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MealOrderItemRequest(
    @NotNull(message = "Meal type ID is required") Long mealTypeId,
    @NotNull(message = "Quantity is required") @Min(value = 1, message = "Quantity must be at least 1") Integer quantity) {}
