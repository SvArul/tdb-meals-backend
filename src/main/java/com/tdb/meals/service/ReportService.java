package com.tdb.meals.service;

import com.tdb.meals.config.TimeConfig;
import com.tdb.meals.dto.response.DailyCollectionReportResponse;
import com.tdb.meals.dto.response.DailyCollectionReportResponse.MealTypeCollectionItem;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.repository.MealOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

  private final MealOrderRepository mealOrderRepository;
  private final Clock clock;

  public ReportService(MealOrderRepository mealOrderRepository, Clock clock) {
    this.mealOrderRepository = mealOrderRepository;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public DailyCollectionReportResponse getDailyCollectionReport(String centreId, LocalDate date) {
    if (centreId == null || centreId.isBlank()) {
      throw new BusinessException("Centre ID must not be blank");
    }
    String normalizedCentreId = centreId.trim();
    LocalDate reportDate = date != null ? date : LocalDate.now(clock);

    Instant startInclusive = reportDate.atStartOfDay(TimeConfig.IST_ZONE).toInstant();
    Instant endExclusive = reportDate.plusDays(1).atStartOfDay(TimeConfig.IST_ZONE).toInstant();

    List<MealTypeCollectionItem> mealTypes =
        mealOrderRepository
            .summarizeDailyCollection(
                normalizedCentreId, OrderStatus.CONFIRMED, startInclusive, endExclusive)
            .stream()
            .map(
                row ->
                    new MealTypeCollectionItem(
                        (Long) row[0],
                        (String) row[1],
                        ((Number) row[2]).longValue(),
                        ((BigDecimal) row[3]).setScale(2, RoundingMode.HALF_UP)))
            .toList();

    BigDecimal totalAmount =
        mealTypes.stream()
            .map(MealTypeCollectionItem::totalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    long totalMealCount = mealTypes.stream().mapToLong(MealTypeCollectionItem::quantity).sum();

    return new DailyCollectionReportResponse(
        normalizedCentreId,
        reportDate,
        TimeConfig.IST_ZONE.getId(),
        totalAmount,
        totalMealCount,
        mealTypes);
  }
}
