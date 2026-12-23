package com.tdb.meals.service;

import com.tdb.meals.dto.request.CreateMealOrderRequest;
import com.tdb.meals.dto.request.MealOrderItemRequest;
import com.tdb.meals.dto.response.MealOrderItemResponse;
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
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MealOrderService {

  private static final int MAX_PAGE_SIZE = 100;
  private static final Sort STABLE_ORDER_SORT =
      Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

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

    List<Long> sortedMealTypeIds = requestedMealTypeIds.stream().sorted().toList();
    Map<Long, MealType> mealTypesById =
        mealTypeRepository.findAllByIdInForUpdate(sortedMealTypeIds).stream()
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

    List<Long> limitedMealTypeIds =
        sortedMealTypeIds.stream()
            .filter(id -> mealTypesById.get(id).getDailyLimit() != null)
            .toList();
    if (!limitedMealTypeIds.isEmpty()) {
      Map<Long, Long> alreadyOrderedByMealType =
          mealOrderRepository
              .sumOrderedQuantitiesByMealTypeAndDate(
                  limitedMealTypeIds, request.mealDate(), OrderStatus.CONFIRMED)
              .stream()
              .collect(
                  Collectors.toMap(row -> (Long) row[0], row -> ((Number) row[1]).longValue()));

      for (MealOrderItemRequest item : request.items()) {
        MealType mealType = mealTypesById.get(item.mealTypeId());
        Integer dailyLimit = mealType.getDailyLimit();
        if (dailyLimit != null) {
          long alreadyOrdered = alreadyOrderedByMealType.getOrDefault(mealType.getId(), 0L);
          if (alreadyOrdered + item.quantity() > dailyLimit) {
            throw new BusinessException(
                "Daily limit exceeded for meal type '"
                    + mealType.getName()
                    + "' on "
                    + request.mealDate()
                    + ": limit "
                    + dailyLimit
                    + ", already ordered "
                    + alreadyOrdered
                    + ", requested "
                    + item.quantity());
          }
        }
      }
    }

    MealOrder order = new MealOrder();
    order.setCentreId(normalizedCentreId);
    order.setMealDate(request.mealDate());
    order.setPilgrimName(normalizedPilgrimName);
    order.setPilgrimPhone(normalizedPilgrimPhone);
    order.setDiningHall(normalizedDiningHall);
    order.setStatus(OrderStatus.CONFIRMED);
    order.setCreatedAt(clock.instant());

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

  @Transactional
  public MealOrderResponse cancelOrder(Long orderId) {
    MealOrder order =
        mealOrderRepository
            .findByIdForUpdate(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));

    if (order.getStatus() == OrderStatus.CANCELLED) {
      throw new BusinessException("Order " + orderId + " is already cancelled");
    }

    order.setStatus(OrderStatus.CANCELLED);
    order.setCancelledAt(clock.instant());
    mealOrderRepository.save(order);

    MealOrder reloaded = mealOrderRepository.findByIdWithItems(orderId).orElse(order);
    return toResponse(reloaded);
  }

  @Transactional(readOnly = true)
  public PagedResponse<MealOrderResponse> searchOrders(
      String centreId,
      LocalDate mealDate,
      OrderStatus status,
      String pilgrimPhone,
      int page,
      int size) {
    String normalizedCentreId = normalizeRequiredText(centreId, "Centre ID must not be blank");
    String normalizedPhone =
        (pilgrimPhone == null || pilgrimPhone.isBlank()) ? null : pilgrimPhone.trim();

    if (page < 0) {
      throw new BusinessException("Page index must not be negative");
    }
    if (size < 1 || size > MAX_PAGE_SIZE) {
      throw new BusinessException("Page size must be between 1 and " + MAX_PAGE_SIZE);
    }

    Pageable pageable = PageRequest.of(page, size, STABLE_ORDER_SORT);
    Specification<MealOrder> spec =
        (root, query, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          predicates.add(cb.equal(root.get("centreId"), normalizedCentreId));
          if (mealDate != null) {
            predicates.add(cb.equal(root.get("mealDate"), mealDate));
          }
          if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
          }
          if (normalizedPhone != null) {
            predicates.add(cb.equal(root.get("pilgrimPhone"), normalizedPhone));
          }
          return cb.and(predicates.toArray(Predicate[]::new));
        };

    Page<MealOrder> orderPage = mealOrderRepository.findAll(spec, pageable);
    if (orderPage.isEmpty()) {
      return new PagedResponse<>(
          List.of(),
          orderPage.getNumber(),
          orderPage.getSize(),
          orderPage.getTotalElements(),
          orderPage.getTotalPages(),
          orderPage.isFirst(),
          orderPage.isLast());
    }

    List<Long> orderedIds = orderPage.getContent().stream().map(MealOrder::getId).toList();
    Map<Long, MealOrder> ordersById =
        mealOrderRepository.findAllByIdInWithItems(orderedIds).stream()
            .collect(Collectors.toMap(MealOrder::getId, Function.identity()));

    List<MealOrderResponse> content =
        orderedIds.stream().map(ordersById::get).map(this::toResponse).toList();

    return new PagedResponse<>(
        content,
        orderPage.getNumber(),
        orderPage.getSize(),
        orderPage.getTotalElements(),
        orderPage.getTotalPages(),
        orderPage.isFirst(),
        orderPage.isLast());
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
        order.getCancelledAt(),
        itemResponses);
  }
}
