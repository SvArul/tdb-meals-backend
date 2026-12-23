package com.tdb.meals.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateMealTypeRequest(
    @NotBlank(message = "Meal type name is required") @Size(max = 100, message = "Meal type name must not exceed 100 characters") String name,
    @NotNull(message = "Price is required") @DecimalMin(value = "0.01", message = "Price must be greater than zero") @Digits(
            integer = 8,
            fraction = 2,
            message = "Price must have at most 8 integer digits and 2 decimal places")
        BigDecimal price,
    @NotNull(message = "Active flag is required") Boolean active,
    @Min(value = 1, message = "Daily limit must be at least 1") Integer dailyLimit) {

  public UpdateMealTypeRequest(String name, BigDecimal price, Boolean active) {
    this(name, price, active, null);
  }
}
