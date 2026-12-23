# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased] - P4 Cancellation and Daily Collection (`feature/p4-cancellation-and-reports`)

### Added
- Flyway migration `V4__add_order_cancellation_and_reporting.sql` allowing `CANCELLED` in `chk_meal_orders_status`, adding `cancelled_at` timestamp, and adding `idx_meal_orders_centre_status_created_at` index.
- `OrderStatus.CANCELLED` and `POST /api/v1/orders/{orderId}/cancel` endpoint (`MealOrderService.cancelOrder`) with pessimistic order locking (`findByIdForUpdate`), automatically freeing daily limits.
- `GET /api/v1/reports/daily-collection` endpoint (`ReportController`, `ReportService`, `DailyCollectionReportResponse`) computing exact paisa totals and meal counts per meal type using `Asia/Kolkata` (`IST`) day boundaries.
- Unit, MockMvc, and H2 integration tests (`P4CancellationAndReportIntegrationTest`, `ReportControllerTest`, `ReportServiceTest`).

## [0.4.0] - P3 Daily Limits (`PR #4`)

### Added
- Flyway migration `V3__add_daily_limits.sql` adding optional `daily_limit` (`> 0`) on `meal_types` and `idx_meal_order_items_meal_type_order` index for fast per-meal daily quantity aggregation.
- Optional `dailyLimit` field on `MealType`, `CreateMealTypeRequest`, `UpdateMealTypeRequest`, `MealTypeResponse`, and `MealTypeService`.
- Concurrency-safe daily limit enforcement in `MealOrderService.createOrder` using deterministic ascending-ID pessimistic row locking (`SELECT ... FOR UPDATE`) on `MealType` and per-date `CONFIRMED` quantity aggregation.
- Unit and 20-thread concurrent order integration tests (`P3DailyLimitsIntegrationTest`).

## [0.3.0] - P2 Order Search (`PR #2` / `PR #3`)

### Added
- Flyway migration `V2__add_order_search_indexes.sql` adding composite indexes on `meal_orders` for centre/date/status, centre/status, and centre/phone searches with descending `created_at` and `id` sort keys.
- `PagedResponse<T>` DTO for stable paginated API responses.
- `MealOrderRepository` `JpaSpecificationExecutor` support and batch `findAllByIdInWithItems` query to paginate in SQL without in-memory collection fetching or N+1 queries.
- `GET /api/v1/orders` endpoint supporting `centreId`, optional `mealDate`, `status`, and `pilgrimPhone` filters with `page` and `size` pagination.
- `MissingServletRequestParameterException` handling in `GlobalExceptionHandler` returning `400 Bad Request` in `ApiErrorResponse`.
- Unit, MockMvc, and H2 integration tests (`P2OrderSearchIntegrationTest`).

## [0.2.0] - P1 Meals and Orders API (`PR #1`)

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
