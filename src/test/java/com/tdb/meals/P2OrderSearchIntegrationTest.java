package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
class P2OrderSearchIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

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
  void searchByPhoneReturnsOnlyThatPilgrimsOrdersWithinCentre() throws Exception {
    long c1MealId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00");
    long c2MealId = createMealType("CENTRE002", "Breakfast", "40.00");
    LocalDate today = LocalDate.now(clock);
    LocalDate tomorrow = today.plusDays(1);

    long pilgrim1Order1 = placeOrder("CENTRE001", today, "Pilgrim A", "9876543210", c1MealId, 1);
    long pilgrim1Order2 = placeOrder("CENTRE001", tomorrow, "Pilgrim A", "9876543210", c1MealId, 2);
    placeOrder("CENTRE001", today, "Pilgrim B", "9123456789", c1MealId, 1);
    // Same phone at a different centre must not leak into CENTRE001 results
    placeOrder("CENTRE002", today, "Pilgrim A", "9876543210", c2MealId, 1);

    mockMvc
        .perform(
            get("/api/v1/orders")
                .param("centreId", "CENTRE001")
                .param("pilgrimPhone", "9876543210"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.content[0].id").value(pilgrim1Order2))
        .andExpect(jsonPath("$.content[0].pilgrimPhone").value("9876543210"))
        .andExpect(jsonPath("$.content[0].items", hasSize(1)))
        .andExpect(jsonPath("$.content[1].id").value(pilgrim1Order1));

    // Combine mealDate + status + pilgrimPhone filter
    mockMvc
        .perform(
            get("/api/v1/orders")
                .param("centreId", "CENTRE001")
                .param("mealDate", today.toString())
                .param("status", "CONFIRMED")
                .param("pilgrimPhone", "9876543210"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(pilgrim1Order1));
  }

  @Test
  void paginationReturnsStableOrderedPagesWithNoRepeatsOrGaps() throws Exception {
    long mealId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00");
    LocalDate today = LocalDate.now(clock);

    List<Long> createdIds = new ArrayList<>();
    for (int i = 1; i <= 5; i++) {
      createdIds.add(placeOrder("CENTRE001", today, "Pilgrim " + i, "900000000" + i, mealId, i));
    }

    MvcResult page0Result =
        mockMvc
            .perform(
                get("/api/v1/orders")
                    .param("centreId", "CENTRE001")
                    .param("page", "0")
                    .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(5))
            .andExpect(jsonPath("$.totalPages").value(3))
            .andExpect(jsonPath("$.first").value(true))
            .andExpect(jsonPath("$.last").value(false))
            .andExpect(jsonPath("$.content", hasSize(2)))
            .andReturn();

    MvcResult page1Result =
        mockMvc
            .perform(
                get("/api/v1/orders")
                    .param("centreId", "CENTRE001")
                    .param("page", "1")
                    .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.first").value(false))
            .andExpect(jsonPath("$.last").value(false))
            .andExpect(jsonPath("$.content", hasSize(2)))
            .andReturn();

    MvcResult page2Result =
        mockMvc
            .perform(
                get("/api/v1/orders")
                    .param("centreId", "CENTRE001")
                    .param("page", "2")
                    .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(2))
            .andExpect(jsonPath("$.first").value(false))
            .andExpect(jsonPath("$.last").value(true))
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andReturn();

    List<Long> returnedIds = new ArrayList<>();
    returnedIds.addAll(extractIds(page0Result));
    returnedIds.addAll(extractIds(page1Result));
    returnedIds.addAll(extractIds(page2Result));

    // Verify zero repeats and zero gaps across pages
    Set<Long> uniqueReturned = new HashSet<>(returnedIds);
    assertThat(returnedIds).hasSize(5);
    assertThat(uniqueReturned).containsExactlyInAnyOrderElementsOf(createdIds);
  }

  @Test
  void searchIndexesExistInDatabaseSchema() {
    List<String> indexNames =
        jdbcTemplate.queryForList(
            """
            SELECT DISTINCT INDEX_NAME
            FROM INFORMATION_SCHEMA.INDEXES
            WHERE TABLE_NAME = 'MEAL_ORDERS'
            """,
            String.class);

    assertThat(indexNames)
        .contains(
            "IDX_MEAL_ORDERS_CENTRE_DATE_STATUS_SORT",
            "IDX_MEAL_ORDERS_CENTRE_STATUS_SORT",
            "IDX_MEAL_ORDERS_CENTRE_PHONE_SORT");
  }

  @Test
  void swaggerUiAndOpenApiDocsAreAccessibleAndUnknownStaticPathReturns404() throws Exception {
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());

    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());

    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.openapi").isNotEmpty());

    mockMvc
        .perform(get("/tdb-meals-backend/swagger-ui/index.html"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  private List<Long> extractIds(MvcResult result) throws Exception {
    JsonNode content =
        objectMapper.readTree(result.getResponse().getContentAsString()).get("content");
    List<Long> ids = new ArrayList<>();
    for (JsonNode node : content) {
      ids.add(node.get("id").asLong());
    }
    return ids;
  }

  private long createMealType(String centreId, String name, String price) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/centres/" + centreId + "/meal-types")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        { "name": "%s", "price": %s, "active": true }
                        """
                            .formatted(name, price)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }

  private long placeOrder(
      String centreId,
      LocalDate mealDate,
      String pilgrimName,
      String pilgrimPhone,
      long mealTypeId,
      int quantity)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "centreId": "%s",
                          "mealDate": "%s",
                          "pilgrimName": "%s",
                          "pilgrimPhone": "%s",
                          "diningHall": "Main Hall",
                          "items": [{ "mealTypeId": %d, "quantity": %d }]
                        }
                        """
                            .formatted(
                                centreId,
                                mealDate,
                                pilgrimName,
                                pilgrimPhone,
                                mealTypeId,
                                quantity)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }
}
