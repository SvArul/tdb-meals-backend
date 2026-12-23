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

Execute the test suite with Maven:

```bash
mvn clean test
```

## H2 Database Configuration

The application is configured to use an in-memory H2 database in `src/main/resources/application.yml`:

- **JDBC URL**: `jdbc:h2:mem:tdbmeals;DB_CLOSE_DELAY=-1`
- **Driver**: `org.h2.Driver`
- **Username**: `sa`
- **Password**: *(empty)*
- **Hibernate DDL**: `validate` (schema changes are managed via Flyway migrations in `src/main/resources/db/migration`)
