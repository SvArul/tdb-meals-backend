package com.tdb.meals.controller;

import com.tdb.meals.dto.response.DailyCollectionReportResponse;
import com.tdb.meals.service.ReportService;
import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

  private final ReportService reportService;

  public ReportController(ReportService reportService) {
    this.reportService = reportService;
  }

  @GetMapping("/daily-collection")
  public ResponseEntity<DailyCollectionReportResponse> getDailyCollectionReport(
      @RequestParam String centreId, @RequestParam(required = false) LocalDate date) {
    DailyCollectionReportResponse response = reportService.getDailyCollectionReport(centreId, date);
    return ResponseEntity.ok(response);
  }
}
