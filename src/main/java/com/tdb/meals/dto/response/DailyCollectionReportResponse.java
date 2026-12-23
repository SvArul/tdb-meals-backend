package com.tdb.meals.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyCollectionReportResponse(
    String centreId,
    LocalDate date,
    String timezone,
    BigDecimal totalAmount,
    long totalMealCount,
    List<MealTypeCollectionItem> mealTypes) {

  public DailyCollectionReportResponse {
    mealTypes = mealTypes == null ? List.of() : List.copyOf(mealTypes);
  }

  public record MealTypeCollectionItem(
      Long mealTypeId, String mealTypeName, long quantity, BigDecimal totalAmount) {}
}
