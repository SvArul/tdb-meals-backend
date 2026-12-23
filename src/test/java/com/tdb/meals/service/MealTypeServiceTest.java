package com.tdb.meals.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tdb.meals.dto.request.CreateMealTypeRequest;
import com.tdb.meals.dto.request.UpdateMealTypeRequest;
import com.tdb.meals.dto.response.MealTypeResponse;
import com.tdb.meals.entity.MealType;
import com.tdb.meals.exception.DuplicateResourceException;
import com.tdb.meals.exception.ResourceNotFoundException;
import com.tdb.meals.repository.MealTypeRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MealTypeServiceTest {

  @Mock private MealTypeRepository mealTypeRepository;

  @InjectMocks private MealTypeService mealTypeService;

  @Test
  void createMealTypeShouldTrimFieldsAndDefaultActiveToTrue() {
    var request =
        new CreateMealTypeRequest("  Veg Lunch Thali  ", new BigDecimal("60"), null, 2000);
    when(mealTypeRepository.existsByCentreIdAndNameIgnoreCase("sannidhanam", "Veg Lunch Thali"))
        .thenReturn(false);
    when(mealTypeRepository.save(any(MealType.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    MealTypeResponse response = mealTypeService.createMealType("  sannidhanam  ", request);

    ArgumentCaptor<MealType> captor = ArgumentCaptor.forClass(MealType.class);
    verify(mealTypeRepository).save(captor.capture());
    MealType saved = captor.getValue();

    assertThat(saved.getCentreId()).isEqualTo("sannidhanam");
    assertThat(saved.getName()).isEqualTo("Veg Lunch Thali");
    assertThat(saved.getPrice()).isEqualByComparingTo("60.00");
    assertThat(saved.isActive()).isTrue();
    assertThat(saved.getDailyLimit()).isEqualTo(2000);
    assertThat(response.active()).isTrue();
    assertThat(response.dailyLimit()).isEqualTo(2000);
    assertThat(response.price()).isEqualByComparingTo("60.00");
  }

  @Test
  void createMealTypeShouldRespectExplicitActiveFalse() {
    var request = new CreateMealTypeRequest("Dinner", new BigDecimal("50.00"), false);
    when(mealTypeRepository.existsByCentreIdAndNameIgnoreCase("sannidhanam", "Dinner"))
        .thenReturn(false);
    when(mealTypeRepository.save(any(MealType.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    MealTypeResponse response = mealTypeService.createMealType("sannidhanam", request);

    assertThat(response.active()).isFalse();
  }

  @Test
  void createMealTypeShouldRejectDuplicateNameIgnoringCaseAndWhitespace() {
    var request = new CreateMealTypeRequest("  veg lunch thali ", new BigDecimal("60.00"), true);
    when(mealTypeRepository.existsByCentreIdAndNameIgnoreCase("sannidhanam", "veg lunch thali"))
        .thenReturn(true);

    assertThatThrownBy(() -> mealTypeService.createMealType("sannidhanam", request))
        .isInstanceOf(DuplicateResourceException.class)
        .hasMessageContaining("veg lunch thali");

    verify(mealTypeRepository, never()).save(any());
  }

  @Test
  void updateMealTypeShouldUpdateFieldsAndReflectActiveFlag() {
    MealType existing = mealType("sannidhanam", "Breakfast", new BigDecimal("40.00"), true);
    var request = new UpdateMealTypeRequest("  Special Breakfast ", new BigDecimal("45.50"), false);

    when(mealTypeRepository.findByIdAndCentreId(1L, "sannidhanam"))
        .thenReturn(Optional.of(existing));
    when(mealTypeRepository.existsByCentreIdAndNameIgnoreCaseAndIdNot(
            "sannidhanam", "Special Breakfast", 1L))
        .thenReturn(false);
    when(mealTypeRepository.save(existing)).thenReturn(existing);

    MealTypeResponse response = mealTypeService.updateMealType("sannidhanam", 1L, request);

    assertThat(response.name()).isEqualTo("Special Breakfast");
    assertThat(response.price()).isEqualByComparingTo("45.50");
    assertThat(response.active()).isFalse();
  }

  @Test
  void updateMealTypeShouldRejectDuplicateNameInSameCentre() {
    MealType existing = mealType("sannidhanam", "Breakfast", new BigDecimal("40.00"), true);
    var request = new UpdateMealTypeRequest("Veg Lunch Thali", new BigDecimal("60.00"), true);

    when(mealTypeRepository.findByIdAndCentreId(1L, "sannidhanam"))
        .thenReturn(Optional.of(existing));
    when(mealTypeRepository.existsByCentreIdAndNameIgnoreCaseAndIdNot(
            "sannidhanam", "Veg Lunch Thali", 1L))
        .thenReturn(true);

    assertThatThrownBy(() -> mealTypeService.updateMealType("sannidhanam", 1L, request))
        .isInstanceOf(DuplicateResourceException.class);

    verify(mealTypeRepository, never()).save(any());
  }

  @Test
  void getMealTypeShouldThrowResourceNotFoundWhenCentreDoesNotMatch() {
    when(mealTypeRepository.findByIdAndCentreId(1L, "pampa")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> mealTypeService.getMealType("pampa", 1L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("pampa");
  }

  @Test
  void listMealTypesShouldSupportAllAndActiveOnly() {
    MealType activeMeal = mealType("sannidhanam", "Breakfast", new BigDecimal("40.00"), true);
    MealType inactiveMeal = mealType("sannidhanam", "Dinner", new BigDecimal("50.00"), false);

    when(mealTypeRepository.findAllByCentreIdOrderByIdAsc("sannidhanam"))
        .thenReturn(List.of(activeMeal, inactiveMeal));
    when(mealTypeRepository.findAllByCentreIdAndActiveTrueOrderByIdAsc("sannidhanam"))
        .thenReturn(List.of(activeMeal));

    List<MealTypeResponse> all = mealTypeService.listMealTypes("sannidhanam", false);
    List<MealTypeResponse> activeOnly = mealTypeService.listMealTypes("sannidhanam", true);

    assertThat(all).hasSize(2);
    assertThat(activeOnly).hasSize(1);
    assertThat(activeOnly.get(0).name()).isEqualTo("Breakfast");
  }

  private MealType mealType(String centreId, String name, BigDecimal price, boolean active) {
    MealType mt = new MealType();
    mt.setCentreId(centreId);
    mt.setName(name);
    mt.setPrice(price);
    mt.setActive(active);
    return mt;
  }
}
