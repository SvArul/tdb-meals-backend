package com.tdb.meals.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.exception.GlobalExceptionHandler;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.service.MealTypeService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MealTypeController.class)
@Import(GlobalExceptionHandler.class)
class MealTypeControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-23T06:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private MealTypeService mealTypeService;

  @Test
  void createMealTypeShouldReturn201() throws Exception {
    var response =
        new MealTypeResponse(
            1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true, 2000, NOW, NOW);
    when(mealTypeService.createMealType(eq("sannidhanam"), any(CreateMealTypeRequest.class)))
        .thenReturn(response);

    mockMvc
        .perform(
            post("/api/v1/centres/sannidhanam/meal-types")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "Veg Lunch Thali",
                                  "price": 60.00,
                                  "dailyLimit": 2000
                                }
                                """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.centreId").value("sannidhanam"))
        .andExpect(jsonPath("$.name").value("Veg Lunch Thali"))
        .andExpect(jsonPath("$.price").value(60.00))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.dailyLimit").value(2000));
  }

  @Test
  void updateMealTypeShouldReturn200() throws Exception {
    var response =
        new MealTypeResponse(
            1L, "sannidhanam", "Breakfast", new BigDecimal("40.00"), false, 500, NOW, NOW);
    when(mealTypeService.updateMealType(
            eq("sannidhanam"), eq(1L), any(UpdateMealTypeRequest.class)))
        .thenReturn(response);

    mockMvc
        .perform(
            put("/api/v1/centres/sannidhanam/meal-types/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "Breakfast",
                                  "price": 40.00,
                                  "active": false,
                                  "dailyLimit": 500
                                }
                                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.name").value("Breakfast"))
        .andExpect(jsonPath("$.price").value(40.00))
        .andExpect(jsonPath("$.active").value(false))
        .andExpect(jsonPath("$.dailyLimit").value(500));
  }

  @Test
  void listMealTypesShouldDefaultActiveOnlyToFalse() throws Exception {
    var item1 =
        new MealTypeResponse(
            1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true, null, NOW, NOW);
    var item2 =
        new MealTypeResponse(
            2L, "sannidhanam", "Dinner", new BigDecimal("50.00"), false, 100, NOW, NOW);
    when(mealTypeService.listMealTypes("sannidhanam", false)).thenReturn(List.of(item1, item2));

    mockMvc
        .perform(get("/api/v1/centres/sannidhanam/meal-types"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)));

    verify(mealTypeService).listMealTypes("sannidhanam", false);
  }

  @Test
  void listMealTypesShouldSupportActiveOnlyFilter() throws Exception {
    var activeItem =
        new MealTypeResponse(
            1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true, null, NOW, NOW);
    when(mealTypeService.listMealTypes("sannidhanam", true)).thenReturn(List.of(activeItem));

    mockMvc
        .perform(get("/api/v1/centres/sannidhanam/meal-types").param("activeOnly", "true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].active").value(true));

    verify(mealTypeService).listMealTypes("sannidhanam", true);
  }

  @Test
  void getMealTypeShouldReturn200() throws Exception {
    var response =
        new MealTypeResponse(
            1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true, null, NOW, NOW);
    when(mealTypeService.getMealType("sannidhanam", 1L)).thenReturn(response);

    mockMvc
        .perform(get("/api/v1/centres/sannidhanam/meal-types/1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.name").value("Veg Lunch Thali"));
  }

  @Test
  void createMealTypeWithInvalidBodyShouldReturn400ApiErrorResponse() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/centres/sannidhanam/meal-types")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "",
                                  "price": 0
                                }
                                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.error").value("Bad Request"))
        .andExpect(jsonPath("$.path").value("/api/v1/centres/sannidhanam/meal-types"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(2)));
  }

  @Test
  void getUnknownMealTypeShouldReturn404ApiErrorResponse() throws Exception {
    when(mealTypeService.getMealType("sannidhanam", 99L))
        .thenThrow(
            new ResourceNotFoundException("Meal type 99 not found for centre 'sannidhanam'"));

    mockMvc
        .perform(get("/api/v1/centres/sannidhanam/meal-types/99"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.message").value("Meal type 99 not found for centre 'sannidhanam'"))
        .andExpect(jsonPath("$.path").value("/api/v1/centres/sannidhanam/meal-types/99"));
  }
}
