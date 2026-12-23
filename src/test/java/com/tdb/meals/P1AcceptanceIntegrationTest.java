package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.meals.repository.MealOrderRepository;
import com.tdb.meals.repository.MealTypeRepository;
import java.time.Clock;
import java.time.LocalDate;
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
class P1AcceptanceIntegrationTest {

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
  void mealTypeLifecycleAndDuplicateProtection() throws Exception {
    // 1. Create active meal type (omitting active -> defaults to true)
    long lunchId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00", null);

    // 2. Create inactive meal type
    long dinnerId = createMealType("CENTRE001", "Dinner", "50.00", false);

    // 3. Duplicate name (case + whitespace difference) rejected with 409
    mockMvc
        .perform(
            post("/api/v1/centres/CENTRE001/meal-types")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "  veg lunch thali ",
                                  "price": 65.00
                                }
                                """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.path").value("/api/v1/centres/CENTRE001/meal-types"));

    // 4. List all vs activeOnly=true
    mockMvc
        .perform(get("/api/v1/centres/CENTRE001/meal-types"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)));

    mockMvc
        .perform(get("/api/v1/centres/CENTRE001/meal-types").param("activeOnly", "true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(lunchId));

    // 5. Retrieve by ID
    mockMvc
        .perform(get("/api/v1/centres/CENTRE001/meal-types/" + dinnerId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Dinner"))
        .andExpect(jsonPath("$.active").value(false));

    // 6. Update meal type
    mockMvc
        .perform(
            put("/api/v1/centres/CENTRE001/meal-types/" + dinnerId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "Dinner Special",
                                  "price": 55.00,
                                  "active": true
                                }
                                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Dinner Special"))
        .andExpect(jsonPath("$.price").value(55.00))
        .andExpect(jsonPath("$.active").value(true));
  }

  @Test
  void acceptanceOrderCreationPersistenceAndSnapshotImmutability() throws Exception {
    long lunchId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00", true);
    long breakfastId = createMealType("CENTRE001", "Breakfast", "40.00", true);
    LocalDate mealDate = LocalDate.now(clock);

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [
                                    { "mealTypeId": %d, "quantity": 2 },
                                    { "mealTypeId": %d, "quantity": 1 }
                                  ]
                                }
                                """
                            .formatted(mealDate, lunchId, breakfastId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.centreId").value("CENTRE001"))
            .andExpect(jsonPath("$.pilgrimName").value("Test Pilgrim"))
            .andExpect(jsonPath("$.pilgrimPhone").value("9876543210"))
            .andExpect(jsonPath("$.diningHall").value("Main Hall"))
            .andExpect(jsonPath("$.status").value("CONFIRMED"))
            .andExpect(jsonPath("$.totalAmount").value(160.00))
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.items[0].mealTypeName").value("Veg Lunch Thali"))
            .andExpect(jsonPath("$.items[0].unitPrice").value(60.00))
            .andExpect(jsonPath("$.items[0].quantity").value(2))
            .andExpect(jsonPath("$.items[0].lineTotal").value(120.00))
            .andExpect(jsonPath("$.items[1].mealTypeName").value("Breakfast"))
            .andExpect(jsonPath("$.items[1].unitPrice").value(40.00))
            .andExpect(jsonPath("$.items[1].quantity").value(1))
            .andExpect(jsonPath("$.items[1].lineTotal").value(40.00))
            .andReturn();

    long orderId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Update master meal type name and price
    mockMvc
        .perform(
            put("/api/v1/centres/CENTRE001/meal-types/" + lunchId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name": "Deluxe Lunch Thali",
                                  "price": 95.00,
                                  "active": true
                                }
                                """))
        .andExpect(status().isOk());

    // Verify persisted order and snapshot values remain unchanged
    mockMvc
        .perform(get("/api/v1/orders/" + orderId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(orderId))
        .andExpect(jsonPath("$.status").value("CONFIRMED"))
        .andExpect(jsonPath("$.totalAmount").value(160.00))
        .andExpect(jsonPath("$.items[0].mealTypeName").value("Veg Lunch Thali"))
        .andExpect(jsonPath("$.items[0].unitPrice").value(60.00))
        .andExpect(jsonPath("$.items[0].lineTotal").value(120.00));

    assertThat(mealOrderRepository.count()).isEqualTo(1);
    Integer itemCount =
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meal_order_items", Integer.class);
    assertThat(itemCount).isEqualTo(2);
  }

  @Test
  void rejectionScenariosLeaveNoPartialOrderData() throws Exception {
    long activeMealId = createMealType("CENTRE001", "Veg Lunch Thali", "60.00", true);
    long inactiveMealId = createMealType("CENTRE001", "Dinner", "50.00", false);
    long otherCentreMealId = createMealType("CENTRE002", "Breakfast", "40.00", true);

    LocalDate today = LocalDate.now(clock);
    LocalDate yesterday = today.minusDays(1);

    // 1. Inactive meal type (mixed with valid item)
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [
                                    { "mealTypeId": %d, "quantity": 1 },
                                    { "mealTypeId": %d, "quantity": 1 }
                                  ]
                                }
                                """
                        .formatted(today, activeMealId, inactiveMealId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // 2. Unknown meal type ID
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [{ "mealTypeId": 99999, "quantity": 1 }]
                                }
                                """
                        .formatted(today)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));

    // 3. Cross-centre meal type
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [{ "mealTypeId": %d, "quantity": 1 }]
                                }
                                """
                        .formatted(today, otherCentreMealId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // 4. Duplicate meal type IDs
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [
                                    { "mealTypeId": %d, "quantity": 1 },
                                    { "mealTypeId": %d, "quantity": 2 }
                                  ]
                                }
                                """
                        .formatted(today, activeMealId, activeMealId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // 5. Past meal date
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "centreId": "CENTRE001",
                                  "mealDate": "%s",
                                  "pilgrimName": "Test Pilgrim",
                                  "pilgrimPhone": "9876543210",
                                  "diningHall": "Main Hall",
                                  "items": [{ "mealTypeId": %d, "quantity": 1 }]
                                }
                                """
                        .formatted(yesterday, activeMealId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // 6. Invalid / missing request fields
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
        .andExpect(jsonPath("$.fieldErrors", hasSize(6)));

    // 7. Unknown order ID
    mockMvc
        .perform(get("/api/v1/orders/99999"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));

    // Verify zero partial order rows persisted
    assertThat(mealOrderRepository.count()).isZero();
    Integer itemCount =
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meal_order_items", Integer.class);
    assertThat(itemCount).isZero();
  }

  private long createMealType(String centreId, String name, String price, Boolean active)
      throws Exception {
    String payload =
        active == null
            ? """
                  { "name": "%s", "price": %s }
                  """
                .formatted(name, price)
            : """
                  { "name": "%s", "price": %s, "active": %s }
                  """
                .formatted(name, price, active);

    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/centres/" + centreId + "/meal-types")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload))
            .andExpect(status().isCreated())
            .andReturn();

    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    return json.get("id").asLong();
  }
}
