package com.tdb.meals.service;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealOrderItemResponse;
import com.tdb.meals.dto.response.MealOrderResponse;
import com.tdb.meals.entity.MealOrder;
import com.tdb.meals.entity.MealOrderItem;
import com.tdb.meals.entity.MealType;
import com.tdb.meals.entity.OrderStatus;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MealOrderService {

  private final MealOrderRepository mealOrderRepository;
  private final MealTypeRepository mealTypeRepository;
  private final Clock clock;

  public MealOrderService(
      MealOrderRepository mealOrderRepository, MealTypeRepository mealTypeRepository, Clock clock) {
    this.mealOrderRepository = mealOrderRepository;
    this.mealTypeRepository = mealTypeRepository;
    this.clock = clock;
  }

  @Transactional
  public MealOrderResponse createOrder(CreateMealOrderRequest request) {
    String normalizedCentreId =
        normalizeRequiredText(request.centreId(), "Centre ID must not be blank");
    String normalizedPilgrimName =
        normalizeRequiredText(request.pilgrimName(), "Pilgrim name must not be blank");
    String normalizedPilgrimPhone =
        normalizeRequiredText(request.pilgrimPhone(), "Pilgrim phone must not be blank");
    String normalizedDiningHall =
        normalizeRequiredText(request.diningHall(), "Dining hall must not be blank");

    if (request.mealDate() == null) {
      throw new BusinessException("Meal date is required");
    }
    LocalDate todayIst = LocalDate.now(clock);
    if (request.mealDate().isBefore(todayIst)) {
      throw new BusinessException("Meal date cannot be in the past");
    }

    if (request.items() == null || request.items().isEmpty()) {
      throw new BusinessException("Order must contain at least one item");
    }

    Set<Long> requestedMealTypeIds = new LinkedHashSet<>();
    for (MealOrderItemRequest item : request.items()) {
      if (item.mealTypeId() == null) {
        throw new BusinessException("Meal type ID is required");
      }
      if (item.quantity() == null || item.quantity() < 1) {
        throw new BusinessException("Quantity must be at least 1");
      }
      if (!requestedMealTypeIds.add(item.mealTypeId())) {
        throw new BusinessException("Duplicate meal type ID in order: " + item.mealTypeId());
      }
    }

    Map<Long, MealType> mealTypesById =
        mealTypeRepository.findAllById(requestedMealTypeIds).stream()
            .collect(Collectors.toMap(MealType::getId, Function.identity()));

    for (MealOrderItemRequest item : request.items()) {
      MealType mealType = mealTypesById.get(item.mealTypeId());
      if (mealType == null) {
        throw new ResourceNotFoundException("Meal type " + item.mealTypeId() + " not found");
      }
      if (!mealType.getCentreId().equals(normalizedCentreId)) {
        throw new BusinessException(
            "Meal type "
                + mealType.getId()
                + " does not belong to centre '"
                + normalizedCentreId
                + "'");
      }
      if (!mealType.isActive()) {
        throw new BusinessException("Meal type '" + mealType.getName() + "' is inactive");
      }
    }

    MealOrder order = new MealOrder();
    order.setCentreId(normalizedCentreId);
    order.setMealDate(request.mealDate());
    order.setPilgrimName(normalizedPilgrimName);
    order.setPilgrimPhone(normalizedPilgrimPhone);
    order.setDiningHall(normalizedDiningHall);
    order.setStatus(OrderStatus.CONFIRMED);

    BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    for (MealOrderItemRequest itemRequest : request.items()) {
      MealType mealType = mealTypesById.get(itemRequest.mealTypeId());
      BigDecimal unitPrice = mealType.getPrice().setScale(2, RoundingMode.HALF_UP);
      BigDecimal lineTotal =
          unitPrice
              .multiply(BigDecimal.valueOf(itemRequest.quantity()))
              .setScale(2, RoundingMode.HALF_UP);

      MealOrderItem orderItem = new MealOrderItem();
      orderItem.setMealType(mealType);
      orderItem.setMealTypeName(mealType.getName());
      orderItem.setUnitPrice(unitPrice);
      orderItem.setQuantity(itemRequest.quantity());
      orderItem.setLineTotal(lineTotal);

      order.addItem(orderItem);
      totalAmount = totalAmount.add(lineTotal);
    }

    order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));

    MealOrder saved = mealOrderRepository.save(order);
    return toResponse(saved);
  }

  @Transactional(readOnly = true)
  public MealOrderResponse getOrderById(Long orderId) {
    MealOrder order =
        mealOrderRepository
            .findByIdWithItems(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
    return toResponse(order);
  }

  private String normalizeRequiredText(String value, String errorMessage) {
    if (value == null || value.isBlank()) {
      throw new BusinessException(errorMessage);
    }
    return value.trim();
  }

  private MealOrderResponse toResponse(MealOrder order) {
    List<MealOrderItemResponse> itemResponses =
        order.getOrderItems().stream()
            .map(
                item ->
                    new MealOrderItemResponse(
                        item.getMealType().getId(),
                        item.getMealTypeName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getLineTotal()))
            .toList();

    return new MealOrderResponse(
        order.getId(),
        order.getCentreId(),
        order.getMealDate(),
        order.getPilgrimName(),
        order.getPilgrimPhone(),
        order.getDiningHall(),
        order.getStatus(),
        order.getTotalAmount(),
        order.getCreatedAt(),
        itemResponses);
  }
}
