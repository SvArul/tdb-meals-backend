package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import com.tdb.meals.service.MealOrderService;
import com.tdb.meals.service.MealTypeService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class P3DailyLimitsIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @Autowired private MealTypeService mealTypeService;

  @Autowired private MealOrderService mealOrderService;

  @Autowired private MealOrderRepository mealOrderRepository;

  @Autowired private MealTypeRepository mealTypeRepository;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private Clock clock;

  @BeforeEach
  void cleanDatabase() {
    mealOrderRepository.deleteAll();
    mealTypeRepository.deleteAll();
  }

  @Test
  void rejectsOrderExceedingDailyLimitAndAcceptsOrderFittingRemainingLimit() throws Exception {
    MvcResult mealResult =
        mockMvc
            .perform(
                post("/api/v1/centres/CENTRE001/meal-types")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Veg Lunch Thali",
                          "price": 60.00,
                          "active": true,
                          "dailyLimit": 5
                        }
                        """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dailyLimit").value(5))
            .andReturn();

    long mealTypeId =
        objectMapper.readTree(mealResult.getResponse().getContentAsString()).get("id").asLong();
    LocalDate today = LocalDate.now(clock);
    LocalDate tomorrow = today.plusDays(1);

    // 4 already ordered for today
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderJson("CENTRE001", today, mealTypeId, 4)))
        .andExpect(status().isCreated());

    // Ordering 2 more today (4 + 2 = 6 > 5) must be rejected
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderJson("CENTRE001", today, mealTypeId, 2)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // Ordering 1 more today (4 + 1 = 5 <= 5) succeeds
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderJson("CENTRE001", today, mealTypeId, 1)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("CONFIRMED"));

    // Daily limit is per-date: ordering 5 for tomorrow succeeds independently
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderJson("CENTRE001", tomorrow, mealTypeId, 5)))
        .andExpect(status().isCreated());
  }

  @Test
  void simultaneousOrdersRespectDailyLimitUnderConcurrency() throws Exception {
    MealTypeResponse mealType =
        mealTypeService.createMealType(
            "CENTRE001",
            new CreateMealTypeRequest("Veg Lunch Thali", new BigDecimal("60.00"), true, 5));
    LocalDate today = LocalDate.now(clock);

    int threadCount = 20;
    ExecutorService executor = Executors.newFixedThreadPool(threadCount);
    CountDownLatch readyLatch = new CountDownLatch(threadCount);
    CountDownLatch startLatch = new CountDownLatch(1);

    AtomicInteger successCount = new AtomicInteger();
    AtomicInteger rejectedCount = new AtomicInteger();
    List<Future<Void>> futures = new ArrayList<>();

    for (int i = 0; i < threadCount; i++) {
      final int idx = i;
      Callable<Void> task =
          () -> {
            readyLatch.countDown();
            startLatch.await();
            try {
              mealOrderService.createOrder(
                  new CreateMealOrderRequest(
                      "CENTRE001",
                      today,
                      "Pilgrim " + idx,
                      "98765432" + String.format("%02d", idx),
                      "Main Hall",
                      List.of(new MealOrderItemRequest(mealType.id(), 1))));
              successCount.incrementAndGet();
            } catch (BusinessException ex) {
              rejectedCount.incrementAndGet();
            }
            return null;
          };
      futures.add(executor.submit(task));
    }

    assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
    startLatch.countDown();

    for (Future<Void> future : futures) {
      future.get(15, TimeUnit.SECONDS);
    }
    executor.shutdown();
    assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();

    assertThat(successCount.get()).isEqualTo(5);
    assertThat(rejectedCount.get()).isEqualTo(15);

    Integer totalQuantityPersisted =
        jdbcTemplate.queryForObject(
            "SELECT COALESCE(SUM(quantity), 0) FROM meal_order_items WHERE meal_type_id = ?",
            Integer.class,
            mealType.id());
    assertThat(totalQuantityPersisted).isEqualTo(5);
  }

  private String orderJson(String centreId, LocalDate date, long mealTypeId, int quantity) {
    return """
        {
          "centreId": "%s",
          "mealDate": "%s",
          "pilgrimName": "Test Pilgrim",
          "pilgrimPhone": "9876543210",
          "diningHall": "Main Hall",
          "items": [{ "mealTypeId": %d, "quantity": %d }]
        }
        """
        .formatted(centreId, date, mealTypeId, quantity);
  }
}
