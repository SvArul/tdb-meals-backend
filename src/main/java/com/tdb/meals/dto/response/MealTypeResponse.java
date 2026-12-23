package com.tdb.meals.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record MealTypeResponse(
    Long id,
    String centreId,
    String name,
    BigDecimal price,
    boolean active,
    Integer dailyLimit,
    Instant createdAt,
    Instant updatedAt) {}
