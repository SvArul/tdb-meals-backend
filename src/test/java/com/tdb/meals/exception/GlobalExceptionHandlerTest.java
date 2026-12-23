package com.tdb.meals.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  @Test
  void shouldReturn400WithFieldErrorsOnMethodArgumentNotValid() throws Exception {
    mockMvc
        .perform(
            post("/test/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.timestamp").isNotEmpty())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.error").value("Bad Request"))
        .andExpect(jsonPath("$.message").value("Validation failed for one or more fields"))
        .andExpect(jsonPath("$.path").value("/test/validate"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
        .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
        .andExpect(jsonPath("$.fieldErrors[0].message").value("must not be blank"));
  }

  @Test
  void shouldReturn400OnConstraintViolation() throws Exception {
    mockMvc
        .perform(get("/test/constraint-violation"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.path").value("/test/constraint-violation"))
        .andExpect(jsonPath("$.fieldErrors").isArray());
  }

  @Test
  void shouldReturn404OnResourceNotFound() throws Exception {
    mockMvc
        .perform(get("/test/not-found"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.message").value("Order 99 not found"))
        .andExpect(jsonPath("$.path").value("/test/not-found"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
  }

  @Test
  void shouldReturn400OnBusinessException() throws Exception {
    mockMvc
        .perform(get("/test/business"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.message").value("Meal type is inactive"))
        .andExpect(jsonPath("$.path").value("/test/business"));
  }

  @Test
  void shouldReturn409OnDuplicateResource() throws Exception {
    mockMvc
        .perform(get("/test/duplicate"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.error").value("Conflict"))
        .andExpect(jsonPath("$.message").value("Meal type already exists"))
        .andExpect(jsonPath("$.path").value("/test/duplicate"));
  }

  @Test
  void shouldReturn409WithSafeMessageOnDataIntegrityViolation() throws Exception {
    mockMvc
        .perform(get("/test/data-integrity"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.message").value("Request conflicts with existing data constraints"))
        .andExpect(jsonPath("$.message", not(containsString("SQL"))))
        .andExpect(jsonPath("$.message", not(containsString("uq_meal_types"))));
  }

  @Test
  void shouldReturn500WithSafeGenericMessageOnUnexpectedException() throws Exception {
    mockMvc
        .perform(get("/test/unexpected"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.status").value(500))
        .andExpect(jsonPath("$.error").value("Internal Server Error"))
        .andExpect(jsonPath("$.message").value("An unexpected internal error occurred"))
        .andExpect(jsonPath("$.message", not(containsString("secret internal detail"))))
        .andExpect(jsonPath("$.path").value("/test/unexpected"))
        .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
  }

  @RestController
  static class TestController {

    @PostMapping("/test/validate")
    void validate(@Valid @RequestBody DummyRequest request) {}

    @GetMapping("/test/constraint-violation")
    void constraintViolation() {
      throw new ConstraintViolationException("Invalid parameter", Set.of());
    }

    @GetMapping("/test/not-found")
    void notFound() {
      throw new ResourceNotFoundException("Order 99 not found");
    }

    @GetMapping("/test/business")
    void business() {
      throw new BusinessException("Meal type is inactive");
    }

    @GetMapping("/test/duplicate")
    void duplicate() {
      throw new DuplicateResourceException("Meal type already exists");
    }

    @GetMapping("/test/data-integrity")
    void dataIntegrity() {
      throw new DataIntegrityViolationException(
          "SQL [insert into meal_types]; constraint [uq_meal_types]");
    }

    @GetMapping("/test/unexpected")
    void unexpected() {
      throw new RuntimeException("secret internal detail");
    }
  }

  record DummyRequest(@NotBlank(message = "must not be blank") String name) {}
}
