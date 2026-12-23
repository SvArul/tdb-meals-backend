package com.tdb.meals.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateMealOrderRequest(
    @NotBlank(message = "Centre ID is required") @Size(max = 64, message = "Centre ID must not exceed 64 characters") String centreId,
    @NotNull(message = "Meal date is required") LocalDate mealDate,
    @NotBlank(message = "Pilgrim name is required") @Size(max = 100, message = "Pilgrim name must not exceed 100 characters") String pilgrimName,
    @NotBlank(message = "Pilgrim phone is required") @Size(max = 20, message = "Pilgrim phone must not exceed 20 characters") String pilgrimPhone,
    @NotBlank(message = "Dining hall is required") @Size(max = 100, message = "Dining hall must not exceed 100 characters") String diningHall,
    @NotEmpty(message = "Order must contain at least one item") @Valid List<MealOrderItemRequest> items) {}
