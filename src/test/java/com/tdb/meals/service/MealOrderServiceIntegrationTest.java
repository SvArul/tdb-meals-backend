package com.tdb.meals.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MealOrderServiceIntegrationTest {

  @Autowired private MealTypeService mealTypeService;

  @Autowired private MealOrderService mealOrderService;

  @Autowired private Clock clock;

  @Test
  void shouldPersistOrderAndItemsAtomicallyAndPreservePriceSnapshots() {
    MealTypeResponse lunch =
        mealTypeService.createMealType(
            "sannidhanam",
            new CreateMealTypeRequest("Veg Lunch Thali", new BigDecimal("60.00"), true));
    MealTypeResponse breakfast =
        mealTypeService.createMealType(
            "sannidhanam", new CreateMealTypeRequest("Breakfast", new BigDecimal("40.00"), true));

    LocalDate todayIst = LocalDate.now(clock);
    MealOrderResponse created =
        mealOrderService.createOrder(
            new CreateMealOrderRequest(
                "sannidhanam",
                todayIst,
                "Arjun Nair",
                "9876543210",
                "Main Annadanam Hall",
                List.of(
                    new MealOrderItemRequest(lunch.id(), 2),
                    new MealOrderItemRequest(breakfast.id(), 1))));

    assertThat(created.id()).isNotNull();
    assertThat(created.status()).isEqualTo(OrderStatus.CONFIRMED);
    assertThat(created.totalAmount()).isEqualByComparingTo("160.00");

    // Update meal type price and name after order creation
    mealTypeService.updateMealType(
        "sannidhanam",
        lunch.id(),
        new UpdateMealTypeRequest("Special Veg Lunch Thali", new BigDecimal("85.00"), true));

    MealOrderResponse fetched = mealOrderService.getOrderById(created.id());
    assertThat(fetched.totalAmount()).isEqualByComparingTo("160.00");
    assertThat(fetched.items()).hasSize(2);
    assertThat(fetched.items().get(0).mealTypeName()).isEqualTo("Veg Lunch Thali");
    assertThat(fetched.items().get(0).unitPrice()).isEqualByComparingTo("60.00");
    assertThat(fetched.items().get(0).lineTotal()).isEqualByComparingTo("120.00");
  }
}
