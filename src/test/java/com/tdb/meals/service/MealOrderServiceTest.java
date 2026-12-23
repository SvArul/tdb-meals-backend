package com.tdb.meals.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.dto.response.PagedResponse;
import com.tdb.meals.entity.MealOrder;
import com.tdb.meals.entity.MealOrderItem;
import com.tdb.meals.entity.MealType;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class MealOrderServiceTest {

  private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
  // 2026-12-23T06:00:00Z == 2026-12-23T11:30:00+05:30 (IST)
  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-23T06:00:00Z"), IST);

  @Mock private MealOrderRepository mealOrderRepository;

  @Mock private MealTypeRepository mealTypeRepository;

  private MealOrderService mealOrderService;

  @BeforeEach
  void setUp() {
    mealOrderService = new MealOrderService(mealOrderRepository, mealTypeRepository, FIXED_CLOCK);
  }

  @Test
  void createOrderShouldCalculateLineTotalsTotalAmountAndSnapshots() {
    MealType lunch = mealType(1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true);
    MealType breakfast = mealType(2L, "sannidhanam", "Breakfast", new BigDecimal("40.00"), true);

    when(mealTypeRepository.findAllByIdInForUpdate(anyCollection()))
        .thenReturn(List.of(lunch, breakfast));
    when(mealOrderRepository.save(any(MealOrder.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var request =
        new CreateMealOrderRequest(
            "  sannidhanam ",
            LocalDate.of(2026, 12, 23),
            "  Arjun Nair ",
            " 9876543210 ",
            " Main Annadanam Hall ",
            List.of(new MealOrderItemRequest(1L, 2), new MealOrderItemRequest(2L, 1)));

    MealOrderResponse response = mealOrderService.createOrder(request);

    ArgumentCaptor<MealOrder> captor = ArgumentCaptor.forClass(MealOrder.class);
    verify(mealOrderRepository).save(captor.capture());
    MealOrder saved = captor.getValue();

    assertThat(saved.getCentreId()).isEqualTo("sannidhanam");
    assertThat(saved.getPilgrimName()).isEqualTo("Arjun Nair");
    assertThat(saved.getPilgrimPhone()).isEqualTo("9876543210");
    assertThat(saved.getDiningHall()).isEqualTo("Main Annadanam Hall");
    assertThat(saved.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    assertThat(saved.getTotalAmount()).isEqualByComparingTo("160.00");

    assertThat(response.status()).isEqualTo(OrderStatus.CONFIRMED);
    assertThat(response.totalAmount()).isEqualByComparingTo("160.00");
    assertThat(response.items()).hasSize(2);
    assertThat(response.items().get(0).mealTypeName()).isEqualTo("Veg Lunch Thali");
    assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("60.00");
    assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("120.00");
    assertThat(response.items().get(1).mealTypeName()).isEqualTo("Breakfast");
    assertThat(response.items().get(1).unitPrice()).isEqualByComparingTo("40.00");
    assertThat(response.items().get(1).lineTotal()).isEqualByComparingTo("40.00");
  }

  @Test
  void createOrderShouldRejectDuplicateMealTypeIds() {
    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 23),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 1), new MealOrderItemRequest(1L, 2)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Duplicate meal type ID");

    verify(mealTypeRepository, never()).findAllByIdInForUpdate(anyCollection());
    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void createOrderShouldRejectMissingMealType() {
    MealType lunch = mealType(1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true);
    when(mealTypeRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(lunch));

    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 23),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 1), new MealOrderItemRequest(99L, 1)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("99");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void createOrderShouldRejectCrossCentreMealType() {
    MealType otherCentreMeal =
        mealType(1L, "pampa", "Veg Lunch Thali", new BigDecimal("60.00"), true);
    when(mealTypeRepository.findAllByIdInForUpdate(anyCollection()))
        .thenReturn(List.of(otherCentreMeal));

    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 23),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 1)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("does not belong to centre");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void createOrderShouldRejectInactiveMealType() {
    MealType inactiveMeal = mealType(1L, "sannidhanam", "Dinner", new BigDecimal("50.00"), false);
    when(mealTypeRepository.findAllByIdInForUpdate(anyCollection()))
        .thenReturn(List.of(inactiveMeal));

    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 23),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 1)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("inactive");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void createOrderShouldRejectPastMealDateUsingIstClock() {
    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            LocalDate.of(2026, 12, 22),
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 1)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("past");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void getOrderByIdShouldReturnOrderWithItems() {
    MealType lunch = mealType(1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true);
    MealOrder order = new MealOrder();
    order.setCentreId("sannidhanam");
    order.setMealDate(LocalDate.of(2026, 12, 24));
    order.setPilgrimName("Arjun Nair");
    order.setPilgrimPhone("9876543210");
    order.setDiningHall("Main Annadanam Hall");
    order.setStatus(OrderStatus.CONFIRMED);
    order.setTotalAmount(new BigDecimal("120.00"));

    MealOrderItem item = new MealOrderItem();
    item.setMealType(lunch);
    item.setMealTypeName("Veg Lunch Thali");
    item.setUnitPrice(new BigDecimal("60.00"));
    item.setQuantity(2);
    item.setLineTotal(new BigDecimal("120.00"));
    order.addItem(item);

    when(mealOrderRepository.findByIdWithItems(10L)).thenReturn(Optional.of(order));

    MealOrderResponse response = mealOrderService.getOrderById(10L);

    assertThat(response.centreId()).isEqualTo("sannidhanam");
    assertThat(response.totalAmount()).isEqualByComparingTo("120.00");
    assertThat(response.items()).hasSize(1);
    assertThat(response.items().get(0).mealTypeId()).isEqualTo(1L);
  }

  @Test
  void getOrderByIdShouldThrowResourceNotFoundWhenUnknown() {
    when(mealOrderRepository.findByIdWithItems(999L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> mealOrderService.getOrderById(999L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("999");
  }

  @Test
  void searchOrdersShouldRejectInvalidCentreOrPaginationBounds() {
    assertThatThrownBy(() -> mealOrderService.searchOrders(" ", null, null, null, 0, 20))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Centre ID");

    assertThatThrownBy(() -> mealOrderService.searchOrders("CENTRE001", null, null, null, -1, 20))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Page index");

    assertThatThrownBy(() -> mealOrderService.searchOrders("CENTRE001", null, null, null, 0, 0))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Page size");

    assertThatThrownBy(() -> mealOrderService.searchOrders("CENTRE001", null, null, null, 0, 101))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Page size");
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchOrdersShouldSkipItemBatchQueryWhenPageIsEmpty() {
    when(mealOrderRepository.findAll(any(Specification.class), any(Pageable.class)))
        .thenReturn(Page.empty());

    PagedResponse<MealOrderResponse> result =
        mealOrderService.searchOrders("CENTRE001", null, null, "9999999999", 0, 20);

    assertThat(result.content()).isEmpty();
    assertThat(result.totalElements()).isZero();
    verify(mealOrderRepository, never()).findAllByIdInWithItems(anyCollection());
  }

  @Test
  void createOrderShouldRejectWhenDailyLimitWouldBeExceeded() {
    MealType lunch = mealType(1L, "sannidhanam", "Veg Lunch Thali", new BigDecimal("60.00"), true);
    lunch.setDailyLimit(5);
    LocalDate date = LocalDate.of(2026, 12, 23);

    when(mealTypeRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(lunch));
    when(mealOrderRepository.sumOrderedQuantitiesByMealTypeAndDate(
            List.of(1L), date, OrderStatus.CONFIRMED))
        .thenReturn(List.<Object[]>of(new Object[] {1L, 4L}));

    var request =
        new CreateMealOrderRequest(
            "sannidhanam",
            date,
            "Arjun Nair",
            "9876543210",
            "Main Annadanam Hall",
            List.of(new MealOrderItemRequest(1L, 2)));

    assertThatThrownBy(() -> mealOrderService.createOrder(request))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Daily limit exceeded");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void cancelOrderShouldTransitionConfirmedOrderToCancelled() {
    MealOrder order = new MealOrder();
    order.setCentreId("sannidhanam");
    order.setMealDate(LocalDate.of(2026, 12, 23));
    order.setPilgrimName("Arjun Nair");
    order.setPilgrimPhone("9876543210");
    order.setDiningHall("Main Annadanam Hall");
    order.setStatus(OrderStatus.CONFIRMED);
    order.setTotalAmount(new BigDecimal("60.00"));

    when(mealOrderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
    when(mealOrderRepository.save(order)).thenReturn(order);
    when(mealOrderRepository.findByIdWithItems(10L)).thenReturn(Optional.of(order));

    MealOrderResponse response = mealOrderService.cancelOrder(10L);

    assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(response.cancelledAt()).isEqualTo(FIXED_CLOCK.instant());
    verify(mealOrderRepository).save(order);
  }

  @Test
  void cancelOrderShouldRejectAlreadyCancelledOrder() {
    MealOrder order = new MealOrder();
    order.setStatus(OrderStatus.CANCELLED);
    when(mealOrderRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(order));

    assertThatThrownBy(() -> mealOrderService.cancelOrder(10L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("already cancelled");

    verify(mealOrderRepository, never()).save(any());
  }

  @Test
  void cancelOrderShouldThrowResourceNotFoundWhenUnknown() {
    when(mealOrderRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> mealOrderService.cancelOrder(999L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("999");
  }

  private MealType mealType(
      Long id, String centreId, String name, BigDecimal price, boolean active) {
    MealType mt = new MealType();
    mt.setCentreId(centreId);
    mt.setName(name);
    mt.setPrice(price);
    mt.setActive(active);
    try {
      var idField = MealType.class.getDeclaredField("id");
      idField.setAccessible(true);
      idField.set(mt, id);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
    return mt;
  }
}
