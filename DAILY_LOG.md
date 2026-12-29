# Daily Development Log

## Day 1 — 2026-12-29

- **Objectives:** Initialize the Spring Boot project and prepare its base configuration and package structure.
- **Work completed:** Spring Boot project initialized; MySQL properties configured; backend package structure created; `DocTemplate` entity and `TemplateType` enum implemented; `README.md`, `DAILY_LOG.md`, `AI_LOG.md`, and `docs/design.md` created. PDF generation and database integration are not complete.
- **Files created or modified:** `README.md`, `DAILY_LOG.md`, `AI_LOG.md`, `docs/design.md`, `src/main/java/com/growfin/document_generation/entity/DocTemplate.java`, and `src/main/java/com/growfin/document_generation/entity/TemplateType.java`. The existing `src/main/resources/application.properties` contains the MySQL configuration.
- **Concepts learned:** Spring Boot project structure, externalized database configuration, JPA entity mapping, enum persistence, and timestamp lifecycle callbacks.
- **Testing performed and actual results:** Verified Java 27.0.1.1 and Maven 3.10.2. Ran `.\mvnw.cmd clean compile`; result: **BUILD SUCCESS**. This verifies compilation only; no database integration tests or PDF generation tests were completed.
- **Challenges and solutions:** Keep database credentials outside source control by using the `DB_PASSWORD` environment variable.
- **Git commit reference:** None. GitHub initialization and push are still pending.
- **Next day's plan:** Implement template persistence incrementally, then add and verify template repository/API behavior.

## Day 2 — 2026-12-29

- **Objectives:** Implement and verify the template management CRUD REST API.
- **Work completed:** Added DTO-based template create/read/update/delete endpoints, a service interface and implementation, Jakarta validation including JSON-object sample data validation, duplicate-name and not-found exceptions, and a global API error handler. Template routes are currently public while JWT authentication remains a later phase.
- **Files created or modified:** Added `src/main/java/com/growfin/document_generation/controller/TemplateController.java`; `config/SecurityConfig.java`; `dto/TemplateRequest.java`, `dto/TemplateResponse.java`, `dto/ValidJsonObject.java`, and `dto/JsonObjectValidator.java`; `exception/ApiError.java`, `exception/DuplicateTemplateNameException.java`, `exception/GlobalExceptionHandler.java`, and `exception/TemplateNotFoundException.java`; `service/TemplateService.java` and `service/TemplateServiceImpl.java`; `src/test/java/com/growfin/document_generation/service/TemplateServiceImplTest.java`; and `src/test/java/com/growfin/document_generation/dto/TemplateRequestValidationTest.java`. Updated `README.md` with the API and progress status.
- **Concepts learned:** DTO boundary design, Spring Data repository use through a service abstraction, Bean Validation, and centralized REST error mapping.
- **Testing performed and actual results:** `.\mvnw.cmd clean compile` completed with **BUILD SUCCESS** using JDK 27.0.1.1. Focused service and validation unit tests completed with **8 tests passing**. The final `.\mvnw.cmd clean test` run compiled sources and reported **9 tests total: 8 passed and 1 errored**. All service and DTO-validation tests passed; the existing application context test failed because MySQL returned `Access denied for user 'root'@'localhost'`. MySQL integration has not passed.
- **Challenges and solutions:** Maven initially selected JDK 24.0.2, which cannot compile the configured Java 27 target. Set `JAVA_HOME` for the Maven command to the installed JDK 27.0.1.1 without changing project configuration. The full test run remains blocked by the configured local MySQL credentials.
- **Git commit reference:** None; no commit created.
- **Next day's plan:** Resolve local test database credentials or provide an isolated test database, then add HTTP-level endpoint tests. Continue with frontend integration after review.
