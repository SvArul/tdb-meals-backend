package com.tdb.meals.service;

import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.entity.MealType;
import com.tdb.meals.exception.BusinessException;
import com.tdb.meals.exception.DuplicateResourceException;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.repository.MealTypeRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MealTypeService {

  private final MealTypeRepository mealTypeRepository;

  public MealTypeService(MealTypeRepository mealTypeRepository) {
    this.mealTypeRepository = mealTypeRepository;
  }

  @Transactional
  public MealTypeResponse createMealType(String centreId, CreateMealTypeRequest request) {
    String normalizedCentreId = normalizeRequiredText(centreId, "Centre ID must not be blank");
    String normalizedName =
        normalizeRequiredText(request.name(), "Meal type name must not be blank");
    BigDecimal normalizedPrice = normalizePrice(request.price());

    if (mealTypeRepository.existsByCentreIdAndNameIgnoreCase(normalizedCentreId, normalizedName)) {
      throw new DuplicateResourceException(
          "Meal type '"
              + normalizedName
              + "' already exists for centre '"
              + normalizedCentreId
              + "'");
    }

    MealType mealType = new MealType();
    mealType.setCentreId(normalizedCentreId);
    mealType.setName(normalizedName);
    mealType.setPrice(normalizedPrice);
    mealType.setActive(request.active() == null || request.active());
    mealType.setDailyLimit(normalizeDailyLimit(request.dailyLimit()));

    MealType saved = mealTypeRepository.save(mealType);
    return toResponse(saved);
  }

  @Transactional
  public MealTypeResponse updateMealType(
      String centreId, Long mealTypeId, UpdateMealTypeRequest request) {
    String normalizedCentreId = normalizeRequiredText(centreId, "Centre ID must not be blank");
    String normalizedName =
        normalizeRequiredText(request.name(), "Meal type name must not be blank");
    BigDecimal normalizedPrice = normalizePrice(request.price());

    if (request.active() == null) {
      throw new BusinessException("Active flag is required");
    }
    Integer normalizedDailyLimit = normalizeDailyLimit(request.dailyLimit());

    MealType mealType =
        mealTypeRepository
            .findByIdAndCentreId(mealTypeId, normalizedCentreId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        "Meal type "
                            + mealTypeId
                            + " not found for centre '"
                            + normalizedCentreId
                            + "'"));

    if (mealTypeRepository.existsByCentreIdAndNameIgnoreCaseAndIdNot(
        normalizedCentreId, normalizedName, mealTypeId)) {
      throw new DuplicateResourceException(
          "Meal type '"
              + normalizedName
              + "' already exists for centre '"
              + normalizedCentreId
              + "'");
    }

    mealType.setName(normalizedName);
    mealType.setPrice(normalizedPrice);
    mealType.setActive(request.active());
    mealType.setDailyLimit(normalizedDailyLimit);

    MealType updated = mealTypeRepository.save(mealType);
    return toResponse(updated);
  }

  @Transactional(readOnly = true)
  public MealTypeResponse getMealType(String centreId, Long mealTypeId) {
    String normalizedCentreId = normalizeRequiredText(centreId, "Centre ID must not be blank");

    MealType mealType =
        mealTypeRepository
            .findByIdAndCentreId(mealTypeId, normalizedCentreId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        "Meal type "
                            + mealTypeId
                            + " not found for centre '"
                            + normalizedCentreId
                            + "'"));

    return toResponse(mealType);
  }

  @Transactional(readOnly = true)
  public List<MealTypeResponse> listMealTypes(String centreId, boolean activeOnly) {
    String normalizedCentreId = normalizeRequiredText(centreId, "Centre ID must not be blank");

    List<MealType> mealTypes =
        activeOnly
            ? mealTypeRepository.findAllByCentreIdAndActiveTrueOrderByIdAsc(normalizedCentreId)
            : mealTypeRepository.findAllByCentreIdOrderByIdAsc(normalizedCentreId);

    return mealTypes.stream().map(this::toResponse).toList();
  }

  private String normalizeRequiredText(String value, String errorMessage) {
    if (value == null || value.isBlank()) {
      throw new BusinessException(errorMessage);
    }
    return value.trim();
  }

  private BigDecimal normalizePrice(BigDecimal price) {
    if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
      throw new BusinessException("Price must be greater than zero");
    }
    if (price.stripTrailingZeros().scale() > 2) {
      throw new BusinessException("Price must not have more than 2 decimal places");
    }
    return price.setScale(2, RoundingMode.UNNECESSARY);
  }

  private Integer normalizeDailyLimit(Integer dailyLimit) {
    if (dailyLimit != null && dailyLimit < 1) {
      throw new BusinessException("Daily limit must be at least 1");
    }
    return dailyLimit;
  }

  private MealTypeResponse toResponse(MealType mealType) {
    return new MealTypeResponse(
        mealType.getId(),
        mealType.getCentreId(),
        mealType.getName(),
        mealType.getPrice(),
        mealType.isActive(),
        mealType.getDailyLimit(),
        mealType.getCreatedAt(),
        mealType.getUpdatedAt());
  }
}
