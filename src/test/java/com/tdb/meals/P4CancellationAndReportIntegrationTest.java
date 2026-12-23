package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.meals.config.TimeConfig;
import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import com.tdb.meals.service.MealOrderService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class P4CancellationAndReportIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @Autowired private MealOrderRepository mealOrderRepository;

  @Autowired private MealTypeRepository mealTypeRepository;

  @Autowired private TransactionTemplate transactionTemplate;

  @Autowired private Clock clock;

  @BeforeEach
  void cleanDatabase() {
    mealOrderRepository.deleteAll();
    mealTypeRepository.deleteAll();
  }

  @Test
  void cancelledOrderFreesDailyLimitAndIsExcludedFromDailyCollectionReport() throws Exception {
    long lunchId = createMealType("CENTRE001", "Veg Lunch Thali", "60.05", 5);
    long breakfastId = createMealType("CENTRE001", "Breakfast", "40.10", 5);
    LocalDate todayIst = LocalDate.now(clock);

    // Order 1 consumes all 5 Veg Lunch Thali quota
    MvcResult order1Result =
        mockMvc
            .perform(
                post("/api/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "centreId": "CENTRE001",
                          "mealDate": "%s",
                          "pilgrimName": "Pilgrim One",
                          "pilgrimPhone": "9876543210",
                          "diningHall": "Main Hall",
                          "items": [{ "mealTypeId": %d, "quantity": 5 }]
                        }
                        """
                            .formatted(todayIst, lunchId)))
            .andExpect(status().isCreated())
            .andReturn();
    long order1Id =
        objectMapper.readTree(order1Result.getResponse().getContentAsString()).get("id").asLong();

    // Limit reached: ordering 1 more must be rejected
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "centreId": "CENTRE001",
                      "mealDate": "%s",
                      "pilgrimName": "Pilgrim Two",
                      "pilgrimPhone": "9876543211",
                      "diningHall": "Main Hall",
                      "items": [{ "mealTypeId": %d, "quantity": 1 }]
                    }
                    """
                        .formatted(todayIst, lunchId)))
        .andExpect(status().isBadRequest());

    // Cancel Order 1
    mockMvc
        .perform(post("/api/v1/orders/" + order1Id + "/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"))
        .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

    // Re-cancelling must fail
    mockMvc
        .perform(post("/api/v1/orders/" + order1Id + "/cancel"))
        .andExpect(status().isBadRequest());

    // Daily limit is available again: Order 2 succeeds (3 * 60.05 = 180.15, 2 * 40.10 = 80.20)
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "centreId": "CENTRE001",
                      "mealDate": "%s",
                      "pilgrimName": "Pilgrim Two",
                      "pilgrimPhone": "9876543211",
                      "diningHall": "Main Hall",
                      "items": [
                        { "mealTypeId": %d, "quantity": 3 },
                        { "mealTypeId": %d, "quantity": 2 }
                      ]
                    }
                    """
                        .formatted(todayIst, lunchId, breakfastId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.totalAmount").value(260.35));

    // Report excludes cancelled Order 1 and matches sum of meal types to the paisa
    MvcResult reportResult =
        mockMvc
            .perform(
                get("/api/v1/reports/daily-collection")
                    .param("centreId", "CENTRE001")
                    .param("date", todayIst.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.centreId").value("CENTRE001"))
            .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
            .andExpect(jsonPath("$.totalAmount").value(260.35))
            .andExpect(jsonPath("$.totalMealCount").value(5))
            .andExpect(jsonPath("$.mealTypes", hasSize(2)))
            .andExpect(jsonPath("$.mealTypes[0].mealTypeName").value("Veg Lunch Thali"))
            .andExpect(jsonPath("$.mealTypes[0].quantity").value(3))
            .andExpect(jsonPath("$.mealTypes[0].totalAmount").value(180.15))
            .andExpect(jsonPath("$.mealTypes[1].mealTypeName").value("Breakfast"))
            .andExpect(jsonPath("$.mealTypes[1].quantity").value(2))
            .andExpect(jsonPath("$.mealTypes[1].totalAmount").value(80.20))
            .andReturn();

    JsonNode reportJson = objectMapper.readTree(reportResult.getResponse().getContentAsString());
    BigDecimal reportedTotal = reportJson.get("totalAmount").decimalValue();
    BigDecimal sumOfMealTypes = BigDecimal.ZERO;
    for (JsonNode mt : reportJson.get("mealTypes")) {
      sumOfMealTypes = sumOfMealTypes.add(mt.get("totalAmount").decimalValue());
    }
    assertThat(reportedTotal).isEqualByComparingTo(sumOfMealTypes);
  }

  @Test
  void orderPlacedAt0015IstIsCountedOnThatIstDate() throws Exception {
    long lunchId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00", 100);

    // 2026-12-23 00:15 IST == 2026-12-22 18:45 UTC (previous UTC day!)
    Clock clockAt0015Ist = Clock.fixed(Instant.parse("2026-12-22T18:45:00Z"), TimeConfig.IST_ZONE);
    MealOrderService serviceAt0015Ist =
        new MealOrderService(mealOrderRepository, mealTypeRepository, clockAt0015Ist);

    MealOrderResponse earlyMorningOrder =
        transactionTemplate.execute(
            status ->
                serviceAt0015Ist.createOrder(
                    new CreateMealOrderRequest(
                        "CENTRE001",
                        LocalDate.of(2026, 12, 23),
                        "Early Pilgrim",
                        "9876543210",
                        "Main Hall",
                        List.of(new MealOrderItemRequest(lunchId, 2)))));

    assertThat(earlyMorningOrder.createdAt()).isEqualTo(Instant.parse("2026-12-22T18:45:00Z"));

    // Must be counted on 2026-12-23 IST
    mockMvc
        .perform(
            get("/api/v1/reports/daily-collection")
                .param("centreId", "CENTRE001")
                .param("date", "2026-12-23"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAmount").value(120.00))
        .andExpect(jsonPath("$.totalMealCount").value(2))
        .andExpect(jsonPath("$.mealTypes", hasSize(1)));

    // Must NOT be counted on 2026-12-22 IST
    mockMvc
        .perform(
            get("/api/v1/reports/daily-collection")
                .param("centreId", "CENTRE001")
                .param("date", "2026-12-22"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAmount").value(0))
        .andExpect(jsonPath("$.totalMealCount").value(0))
        .andExpect(jsonPath("$.mealTypes", hasSize(0)));
  }

  private long createMealType(String centreId, String name, String price, Integer dailyLimit)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/centres/" + centreId + "/meal-types")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "%s",
                          "price": %s,
                          "active": true,
                          "dailyLimit": %d
                        }
                        """
                            .formatted(name, price, dailyLimit)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }
}
