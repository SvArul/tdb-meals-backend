package com.tdb.meals.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tdb.meals.config.TimeConfig;
import com.tdb.meals.dto.response.DailyCollectionReportResponse;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.repository.MealOrderRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-12-23T06:00:00Z"), TimeConfig.IST_ZONE);

  @Mock private MealOrderRepository mealOrderRepository;

  private ReportService reportService;

  @BeforeEach
  void setUp() {
    reportService = new ReportService(mealOrderRepository, FIXED_CLOCK);
  }

  @Test
  void getDailyCollectionReportShouldUseIstBoundariesAndExactPaisaTotals() {
    LocalDate date = LocalDate.of(2026, 12, 23);
    Instant expectedStart = Instant.parse("2026-12-22T18:30:00Z"); // 2026-12-23T00:00+05:30
    Instant expectedEnd = Instant.parse("2026-12-23T18:30:00Z"); // 2026-12-24T00:00+05:30

    when(mealOrderRepository.summarizeDailyCollection(
            "CENTRE001", OrderStatus.CONFIRMED, expectedStart, expectedEnd))
        .thenReturn(
            List.<Object[]>of(
                new Object[] {1L, "Veg Lunch Thali", 3L, new BigDecimal("100.05")},
                new Object[] {2L, "Breakfast", 2L, new BigDecimal("39.90")}));

    DailyCollectionReportResponse report =
        reportService.getDailyCollectionReport("  CENTRE001 ", date);

    assertThat(report.centreId()).isEqualTo("CENTRE001");
    assertThat(report.date()).isEqualTo(date);
    assertThat(report.timezone()).isEqualTo("Asia/Kolkata");
    assertThat(report.totalAmount()).isEqualByComparingTo("139.95");
    assertThat(report.totalMealCount()).isEqualTo(5L);
    assertThat(report.mealTypes()).hasSize(2);
    verify(mealOrderRepository)
        .summarizeDailyCollection("CENTRE001", OrderStatus.CONFIRMED, expectedStart, expectedEnd);
  }

  @Test
  void getDailyCollectionReportShouldRejectBlankCentreId() {
    assertThatThrownBy(
            () -> reportService.getDailyCollectionReport(" ", LocalDate.now(FIXED_CLOCK)))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Centre ID");
  }
}
