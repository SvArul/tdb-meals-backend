# TDB Meals Backend

Base Spring Boot Maven project for the TDB Meals Backend assessment.

## Technology Stack

- **Java**: 17
- **Framework**: Spring Boot 3.5.16
- **Build Tool**: Maven
- **Database**: H2 (in-memory)
- **Persistence**: Spring Data JPA (Hibernate)
- **Database Migrations**: Flyway
- **Validation**: Jakarta Validation (`spring-boot-starter-validation`)
- **Testing**: JUnit 5 & Mockito (`spring-boot-starter-test`)

## Prerequisites

- Java Development Kit (JDK) 17
- Apache Maven 3.9+

## How to Run the Application

From the project root directory, run:

```bash
mvn spring-boot:run
```

Or build the executable JAR and run it:

```bash
mvn clean package
java -jar target/tdb-meals-backend-0.0.1-SNAPSHOT.jar
```

## How to Run Tests

Execute the test suite or full verification (including Spotless formatting check):

```bash
mvn clean test
mvn clean verify
```

To auto-format Java source files using Google Java Format:

```bash
mvn spotless:apply
```

## Web Portal & Swagger / OpenAPI UI

Once the application is running, open any of the following in your browser:

- **Animated Meals Portal**: `http://localhost:8080/tdb-meals-backend/`
- **Swagger UI**: `http://localhost:8080/tdb-meals-backend/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/tdb-meals-backend/v3/api-docs`

## H2 Database Configuration

The application is configured to use an in-memory H2 database in `src/main/resources/application.yml`:

- **JDBC URL**: `jdbc:h2:mem:tdbmeals;DB_CLOSE_DELAY=-1`
- **Driver**: `org.h2.Driver`
- **Username**: `sa`
- **Password**: *(empty)*
- **Hibernate DDL**: `validate` (schema changes are managed via Flyway migrations in `src/main/resources/db/migration`)

### Opening the H2 Web Console

1. Start the application (`mvn spring-boot:run`).
2. Open `http://localhost:8080/tdb-meals-backend/h2-console` in your browser.
3. Enter:
   - **JDBC URL**: `jdbc:h2:mem:tdbmeals`
   - **User Name**: `sa`
   - **Password**: *(leave blank)*
4. Click **Connect**.

## Pull Requests

- **P1 – Meals and Orders API**: [PR #1](https://github.com/SvArul/tdb-meals-backend/pull/1) (`feature/p1-meals`)
- **P2 – Order Search**: [PR #2](https://github.com/SvArul/tdb-meals-backend/pull/2) & [PR #3](https://github.com/SvArul/tdb-meals-backend/pull/3) (`feature/p2-order-search`)
- **P3 – Daily Limits**: [PR #4](https://github.com/SvArul/tdb-meals-backend/pull/4) (`feature/p3-daily-limits`)
- **P4 – Cancellation and Daily Collection**: [PR #5](https://github.com/SvArul/tdb-meals-backend/pull/5) (`feature/p4-cancellation-and-reports`)
