package com.tdb.meals.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RequestDtoValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    validator = Validation.buildDefaultValidatorFactory().getValidator();
  }

  @Test
  void createMealTypeRequestShouldAllowNullActiveAndRejectInvalidPrice() {
    var valid = new CreateMealTypeRequest("Veg Lunch Thali", new BigDecimal("60.00"), null);
    assertThat(validator.validate(valid)).isEmpty();

    var zeroPrice = new CreateMealTypeRequest("Veg Lunch Thali", BigDecimal.ZERO, true);
    Set<ConstraintViolation<CreateMealTypeRequest>> zeroViolations = validator.validate(zeroPrice);
    assertThat(zeroViolations)
        .extracting(v -> v.getPropertyPath().toString())
        .containsExactly("price");

    var tooManyDecimals = new CreateMealTypeRequest("Breakfast", new BigDecimal("40.123"), true);
    Set<ConstraintViolation<CreateMealTypeRequest>> decimalViolations =
        validator.validate(tooManyDecimals);
    assertThat(decimalViolations)
        .extracting(v -> v.getPropertyPath().toString())
        .containsExactly("price");
  }

  @Test
  void updateMealTypeRequestShouldRequireActive() {
    var missingActive = new UpdateMealTypeRequest("Breakfast", new BigDecimal("40.00"), null);
    Set<ConstraintViolation<UpdateMealTypeRequest>> violations = validator.validate(missingActive);
    assertThat(violations)
        .extracting(v -> v.getPropertyPath().toString())
        .containsExactly("active");
  }

  @Test
  void createMealOrderRequestShouldValidateNestedItemsAndRequiredFields() {
    var valid =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 24),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 2)));
    assertThat(validator.validate(valid)).isEmpty();

    var invalid =
        new CreateMealOrderRequest(
            " ", null, "", "123456789012345678901", "", List.of(new MealOrderItemRequest(null, 0)));
    Set<ConstraintViolation<CreateMealOrderRequest>> violations = validator.validate(invalid);
    assertThat(violations)
        .extracting(v -> v.getPropertyPath().toString())
        .containsExactlyInAnyOrder(
            "centreId",
            "mealDate",
            "pilgrimName",
            "pilgrimPhone",
            "diningHall",
            "items[0].mealTypeId",
            "items[0].quantity");
  }

  @Test
  void createMealOrderRequestShouldRejectEmptyItems() {
    var emptyItems =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 24),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of());
    Set<ConstraintViolation<CreateMealOrderRequest>> violations = validator.validate(emptyItems);
    assertThat(violations).extracting(v -> v.getPropertyPath().toString()).containsExactly("items");
  }
}
