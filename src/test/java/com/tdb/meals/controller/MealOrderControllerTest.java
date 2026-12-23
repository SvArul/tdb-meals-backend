package com.tdb.meals.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealOrderItemResponse;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.dto.response.PagedResponse;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.exception.GlobalExceptionHandler;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.service.MealOrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MealOrderController.class)
@Import(GlobalExceptionHandler.class)
class MealOrderControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-23T06:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private MealOrderService mealOrderService;

  @Test
  void createOrderShouldReturn201AndDelegateToService() throws Exception {
    var expectedRequest =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 24),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 2), new MealOrderItemRequest(2L, 1)));
    var response = sampleOrderResponse(101L);
    when(mealOrderService.createOrder(expectedRequest)).thenReturn(response);

    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "sannidhanam",
                                  "mealDate": "2026-12-24",
                                  "pilgrimName": "Arjun Nair",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Annadanam Hall",
                                  "items": [
                                    { "mealTypeId": 1, "quantity": 2 },
                                    { "mealTypeId": 2, "quantity": 1 }
                                  ]
                                }
                                """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(101))
        .andExpect(jsonPath("$.centreId").value("sannidhanam"))
        .andExpect(jsonPath("$.status").value("CONFIRMED"))
        .andExpect(jsonPath("$.totalAmount").value(160.00))
        .andExpect(jsonPath("$.items", hasSize(2)))
        .andExpect(jsonPath("$.items[0].mealTypeName").value("Veg Lunch Thali"))
        .andExpect(jsonPath("$.items[0].lineTotal").value(120.00));

    verify(mealOrderService).createOrder(expectedRequest);
  }

  @Test
  void getOrderByIdShouldReturn200AndDelegateToService() throws Exception {
    var response = sampleOrderResponse(101L);
    when(mealOrderService.getOrderById(101L)).thenReturn(response);

    mockMvc
        .perform(get("/api/v1/orders/101"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(101))
        .andExpect(jsonPath("$.pilgrimName").value("Arjun Nair"))
        .andExpect(jsonPath("$.totalAmount").value(160.00))
        .andExpect(jsonPath("$.items", hasSize(2)));

    verify(mealOrderService).getOrderById(101L);
  }

  @Test
  void createOrderWithInvalidBodyShouldReturn400ApiErrorResponse() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "",
                                  "mealDate": null,
                                  "pilgrimName": "",
                                  "pilgrimPhone": "",
                                  "diningHall": "",
                                  "items": []
                                }
                                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.error").value("Bad Request"))
        .andExpect(jsonPath("$.path").value("/api/v1/orders"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(6)));

    verify(mealOrderService, never()).createOrder(any());
  }

  @Test
  void getUnknownOrderShouldReturn404ApiErrorResponse() throws Exception {
    when(mealOrderService.getOrderById(999L))
        .thenThrow(new ResourceNotFoundException("Order 999 not found"));

    mockMvc
        .perform(get("/api/v1/orders/999"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.message").value("Order 999 not found"))
        .andExpect(jsonPath("$.path").value("/api/v1/orders/999"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(0)));

    verify(mealOrderService).getOrderById(999L);
  }

  @Test
  void searchOrdersShouldReturn200WithPagedResponseAndDefaultPagination() throws Exception {
    var order = sampleOrderResponse(101L);
    var paged = new PagedResponse<>(List.of(order), 0, 20, 1L, 1, true, true);
    when(mealOrderService.searchOrders("CENTRE001", null, null, null, 0, 20)).thenReturn(paged);

    mockMvc
        .perform(get("/api/v1/orders").param("centreId", "CENTRE001"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].id").value(101))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.first").value(true))
        .andExpect(jsonPath("$.last").value(true));

    verify(mealOrderService).searchOrders("CENTRE001", null, null, null, 0, 20);
  }

  @Test
  void searchOrdersShouldForwardFiltersAndPaginationParams() throws Exception {
    LocalDate date = LocalDate.of(2026, 12, 24);
    var paged = new PagedResponse<MealOrderResponse>(List.of(), 1, 10, 0L, 0, false, true);
    when(mealOrderService.searchOrders(
            "CENTRE001", date, OrderStatus.CONFIRMED, "9876543210", 1, 10))
        .thenReturn(paged);

    mockMvc
        .perform(
            get("/api/v1/orders")
                .param("centreId", "CENTRE001")
                .param("mealDate", "2026-12-24")
                .param("status", "CONFIRMED")
                .param("pilgrimPhone", "9876543210")
                .param("page", "1")
                .param("size", "10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(10));

    verify(mealOrderService)
        .searchOrders("CENTRE001", date, OrderStatus.CONFIRMED, "9876543210", 1, 10);
  }

  @Test
  void searchOrdersWithoutCentreIdShouldReturn400ApiErrorResponse() throws Exception {
    mockMvc
        .perform(get("/api/v1/orders"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.error").value("Bad Request"))
        .andExpect(jsonPath("$.path").value("/api/v1/orders"));
  }

  @Test
  void cancelOrderShouldReturn200WithCancelledStatus() throws Exception {
    var cancelled =
        new MealOrderResponse(
            101L,
            "sannidhanam",
            LocalDate.of(2026, 12, 24),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            OrderStatus.CANCELLED,
            new BigDecimal("160.00"),
            NOW,
            NOW,
            List.of());
    when(mealOrderService.cancelOrder(101L)).thenReturn(cancelled);

    mockMvc
        .perform(post("/api/v1/orders/101/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(101))
        .andExpect(jsonPath("$.status").value("CANCELLED"))
        .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

    verify(mealOrderService).cancelOrder(101L);
  }

  private MealOrderResponse sampleOrderResponse(Long orderId) {
    return new MealOrderResponse(
        orderId,
        "sannidhanam",
        LocalDate.of(2026, 12, 24),
        "Arjun Nair",
        "9876543210",
        "Main Annadanam Hall",
        OrderStatus.CONFIRMED,
        new BigDecimal("160.00"),
        NOW,
        List.of(
            new MealOrderItemResponse(
                1L, "Veg Lunch Thali", new BigDecimal("60.00"), 2, new BigDecimal("120.00")),
            new MealOrderItemResponse(
                2L, "Breakfast", new BigDecimal("40.00"), 1, new BigDecimal("40.00"))));
  }
}
