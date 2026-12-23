# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased] - P1 Meals and Orders API (`feature/p1-meals`)

### Added
- Flyway schema migration `V1__init_p1_schema.sql` with `meal_types`, `meal_orders`, and `meal_order_items` tables, positive monetary/quantity check constraints, cascading order item foreign key, and case-insensitive trim-normalized meal type uniqueness per centre (`name_normalized`).
- JPA entity layer (`MealType`, `MealOrder`, `MealOrderItem`, `OrderStatus`) using `BigDecimal`, `LocalDate`, `Instant`, lazy associations, and bidirectional `addItem` consistency.
- Spring Data JPA repositories (`MealTypeRepository`, `MealOrderRepository`) with `LEFT JOIN FETCH` order retrieval to prevent N+1 queries.
- Global exception handling foundation (`GlobalExceptionHandler`, `ApiErrorResponse`, `ResourceNotFoundException`, `BusinessException`, `DuplicateResourceException`) returning one consistent JSON error format.
- Jakarta-validated request/response DTOs (`CreateMealTypeRequest`, `UpdateMealTypeRequest`, `CreateMealOrderRequest`, `MealOrderItemRequest`, `MealTypeResponse`, `MealOrderResponse`, `MealOrderItemResponse`).
- Injectable `Asia/Kolkata` `Clock` configuration (`TimeConfig`).
- Business services (`MealTypeService`, `MealOrderService`) with server-side `BigDecimal` line/order total calculation, inactive/duplicate/cross-centre/past-date validation, and order item name/price snapshots.
- REST controllers (`MealTypeController`, `MealOrderController`) under `/api/v1/centres/{centreId}/meal-types` and `/api/v1/orders`.
- Unit, MockMvc, and H2 integration tests covering P1 acceptance criteria and failure scenarios.
- Maven Spotless (`google-java-format`) bound to `verify` and GitHub Actions CI workflow (`.github/workflows/ci.yml`).
- H2 web console (`/h2-console`) and Swagger/OpenAPI UI (`/swagger-ui.html`) configuration.

## [0.1.0] - Base Project Setup (`main`)

### Added
- Spring Boot `3.5.16` Maven project (`com.tdb:tdb-meals-backend`) on Java 17.
- In-memory H2 datasource, Hibernate `ddl-auto: validate`, Flyway migration support, application entry point, context load test, `README.md`, and `.gitignore`.
