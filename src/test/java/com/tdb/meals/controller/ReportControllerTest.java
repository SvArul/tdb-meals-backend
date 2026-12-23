package com.tdb.meals.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.meals.dto.response.DailyCollectionReportResponse;
import com.tdb.meals.dto.response.DailyCollectionReportResponse.MealTypeCollectionItem;
import com.tdb.meals.exception.GlobalExceptionHandler;
import com.tdb.meals.service.ReportService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@Import(GlobalExceptionHandler.class)
class ReportControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private ReportService reportService;

  @Test
  void getDailyCollectionReportShouldReturn200() throws Exception {
    LocalDate date = LocalDate.of(2026, 12, 23);
    var response =
        new DailyCollectionReportResponse(
            "CENTRE001",
            date,
            "Asia/Kolkata",
            new BigDecimal("160.00"),
            3L,
            List.of(
                new MealTypeCollectionItem(1L, "Veg Lunch Thali", 2L, new BigDecimal("120.00")),
                new MealTypeCollectionItem(2L, "Breakfast", 1L, new BigDecimal("40.00"))));
    when(reportService.getDailyCollectionReport("CENTRE001", date)).thenReturn(response);

    mockMvc
        .perform(
            get("/api/v1/reports/daily-collection")
                .param("centreId", "CENTRE001")
                .param("date", "2026-12-23"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.centreId").value("CENTRE001"))
        .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
        .andExpect(jsonPath("$.totalAmount").value(160.00))
        .andExpect(jsonPath("$.totalMealCount").value(3))
        .andExpect(jsonPath("$.mealTypes", hasSize(2)));

    verify(reportService).getDailyCollectionReport("CENTRE001", date);
  }

  @Test
  void getDailyCollectionReportWithoutCentreIdShouldReturn400() throws Exception {
    mockMvc
        .perform(get("/api/v1/reports/daily-collection"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
  }
}
