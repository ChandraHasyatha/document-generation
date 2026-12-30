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
- **Work completed:** Added DTO-based template create/read/update/delete endpoints, a service interface and implementation, Jakarta validation including JSON-object sample data validation, duplicate-name and not-found exceptions, and a global API error handler. Manually tested the CRUD endpoints in Postman and verified the `document_generation.doc_templates` table in MySQL. The final verified record count was 1. Template routes are currently public while JWT authentication remains a later phase.
- **Files created or modified:** Added `src/main/java/com/growfin/document_generation/controller/TemplateController.java`; `config/SecurityConfig.java`; `dto/TemplateRequest.java`, `dto/TemplateResponse.java`, `dto/ValidJsonObject.java`, and `dto/JsonObjectValidator.java`; `exception/ApiError.java`, `exception/DuplicateTemplateNameException.java`, `exception/GlobalExceptionHandler.java`, and `exception/TemplateNotFoundException.java`; `service/TemplateService.java` and `service/TemplateServiceImpl.java`; `src/test/java/com/growfin/document_generation/service/TemplateServiceImplTest.java`; and `src/test/java/com/growfin/document_generation/dto/TemplateRequestValidationTest.java`. Updated `README.md` with the API and progress status.
- **Concepts learned:** DTO boundary design, Spring Data repository use through a service abstraction, Bean Validation, and centralized REST error mapping.
- **Testing performed and actual results:** Manual Postman checks returned `201 Created` for `POST /api/templates`, `200 OK` for `GET /api/templates`, `200 OK` for `GET /api/templates/{id}`, `200 OK` for `PUT /api/templates/{id}`, and `204 No Content` for `DELETE /api/templates/{id}`. Duplicate template name returned `409 Conflict`; empty template name returned `400 Bad Request`. MySQL database `document_generation`, table `doc_templates`, was verified with a final record count of 1. Automated tests: **9 passed, 0 failures, 0 errors**. `.\mvnw.cmd clean compile`: **BUILD SUCCESS**.
- **Challenges and solutions:** Maven initially selected JDK 24.0.2, which cannot compile the configured Java 27 target. Set `JAVA_HOME` for the Maven command to the installed JDK 27.0.1.1 without changing project configuration.
- **Git commit reference:** `706f1c7`.
- **Next day's plan:** Begin frontend integration with the verified template CRUD API, then plan the PDF generation phase.

## Day 3 — 2026-12-29

- **Objectives:** Implement the synchronous PDF generation engine without changing the template schema or CRUD behavior.
- **Work completed:** Added a Mustache-style renderer for escaped values, dotted nested properties, repeating sections, and empty missing values. Added a separate Flying Saucer/OpenPDF adapter, a document-generation service that composes the template and PDF renderer interfaces, and `POST /api/templates/{id}/pdf` returning PDF bytes. Added structured exceptions for malformed JSON, invalid Mustache sections, and conversion failures. No RabbitMQ, MinIO, JWT, or React work was added.
- **Files created or modified:** Modified `pom.xml`, `src/main/java/com/growfin/document_generation/controller/TemplateController.java`, and `src/main/java/com/growfin/document_generation/exception/GlobalExceptionHandler.java`. Added `service/TemplateRenderer.java`, `service/PdfRenderer.java`, `service/MustacheTemplateRenderer.java`, `service/DocumentGenerationService.java`, `service/DocumentGenerationServiceImpl.java`, `integration/FlyingSaucerPdfRenderer.java`, `exception/InvalidTemplateDataException.java`, `exception/InvalidTemplateException.java`, and `exception/PdfRenderingException.java`. Added tests `service/MustacheTemplateRendererTest.java`, `service/DocumentGenerationServiceImplTest.java`, and `integration/FlyingSaucerPdfRendererTest.java`. Updated `README.md` and this log. `AI_LOG.md` records one compile-detected API mistake and correction.
- **Concepts learned:** Keep template substitution and PDF conversion behind separate interfaces; Flying Saucer 10.8.0's supported PDF artifact uses OpenPDF and requires Java 21 or later.
- **Testing performed and actual results:** Full `.\mvnw.cmd clean test` ran 19 tests: **18 passed, 0 failures, 1 error**. All CRUD service, DTO validation, renderer, PDF adapter, and orchestration tests passed, including a generated-PDF signature check and cases for nested placeholders, missing values, repeating sections, malformed JSON, and invalid Mustache sections. The existing `DocumentGenerationApplicationTests.contextLoads` could not connect to MySQL because the local server returned `Access denied for user 'root'@'localhost'`. `.\mvnw.cmd clean compile` completed with **BUILD SUCCESS**. The full suite is not green in this environment.
- **Challenges and solutions:** Maven initially selected JDK 24.0.2; commands were run with `JAVA_HOME` set to the installed JDK 27.0.1.1 without changing the project Java setting. A Jackson 3 node method in the first implementation did not exist; replaced it with the available object/array checks, then reran the test suite.
- **Git commit reference:** No commit created for this phase.
- **Next day's plan:** Resolve the test environment's MySQL credentials and add HTTP-level tests for the PDF endpoint.

## Day 4 — 2026-12-29

- **Objectives:** Add separate local Docker infrastructure for RabbitMQ and S3-compatible object storage.
- **Work completed:** Added Docker Compose configuration for RabbitMQ with its management dashboard, health check, persistent named volume, and the dedicated `document-generation-network`. Replaced the inaccessible MinIO image with SeaweedFS using the official `chrislusf/seaweedfs:latest` image in single-node mini mode, persistent `/data` storage, and a localhost S3-compatible API mapping on port 8333. Added SeaweedFS credential variables to `.env.example`; the actual `.env` file was not read or modified. MinIO was not implemented.
- **Files created or modified:** Updated `docker-compose.yml` and `.env.example`; updated `README.md` with setup, credential, endpoint, volume, and shutdown instructions; updated this log. No application code was modified.
- **Testing performed and actual results:** `docker compose --env-file .env.example config --quiet` completed successfully (exit code 0). User verified in a VS Code PowerShell terminal that RabbitMQ was **Up and healthy**, SeaweedFS was **Up and running**, and `docker compose logs` showed successful startup messages for both services. The RabbitMQ and SeaweedFS images were pulled successfully.
- **Challenges and solutions:** The MinIO registry returned 401 Unauthorized, so the local S3-compatible service was changed to SeaweedFS as requested. Container status and startup were verified by the user in their VS Code PowerShell terminal.
- **Git commit reference:** None.
- **Next day's plan:** Integrate the verified local RabbitMQ and SeaweedFS services with their respective application features in later phases.

## Day 5 — 2026-12-30

- **Objectives:** Add RabbitMQ dependencies and connection/topology configuration without changing PDF generation or adding a worker.
- **Work completed:** Added Spring Boot 4.2.1's RabbitMQ AMQP 0.9 starter. Configured host and port with local defaults and username/password through environment variables. Added a configuration class declaring a durable `document-generation.queue`, durable direct `document-generation.exchange`, and binding with `document-generation.generate`. No publisher, listener, worker, or PDF-flow changes were made.
- **Files created or modified:** Modified `pom.xml`, `src/main/resources/application.properties`, and `README.md`; added `src/main/java/com/growfin/document_generation/config/RabbitMqConfig.java` and `src/test/java/com/growfin/document_generation/config/RabbitMqConfigTest.java`; updated `DAILY_LOG.md`. Docker Compose and `.env` were not modified.
- **Testing performed and actual results:** Verified with Java 27.0.1.1: `.\mvnw.cmd clean test` completed with **22 tests passed, 0 failures, 0 errors; BUILD SUCCESS**. The application context connected to MySQL successfully. All 3 RabbitMQ topology configuration tests passed. This verifies configuration bean declarations; RabbitMQ message publishing and consuming have not been implemented or tested.
- **Challenges and solutions:** An earlier test run failed because the local MySQL credential was rejected. After correcting the local test environment, the full suite passed. No credentials were recorded in this log.
- **Git commit reference:** None.
- **Next day's plan:** Implement message publishing and worker processing as separate RabbitMQ phases.

## Day 6 — 2026-12-30

- **Objectives:** Implement a RabbitMQ producer for document-generation jobs without changing synchronous PDF generation or adding a consumer.
- **Work completed:** Added `DocumentGenerationMessage` with a generated UUID document ID, template ID, request timestamp, and immutable metadata map. Added `DocumentGenerationProducer`, which uses constructor-injected `RabbitTemplate` and the existing exchange/routing key. Configured Jackson JSON message conversion so the broker payload is JSON and contains no PDF bytes. Broker publish failures are wrapped in `DocumentGenerationPublishException`. The synchronous PDF endpoint is unchanged and does not invoke the producer. No consumer or worker was implemented.
- **Files created or modified:** Added `src/main/java/com/growfin/document_generation/dto/DocumentGenerationMessage.java`, `src/main/java/com/growfin/document_generation/service/DocumentGenerationProducer.java`, `src/main/java/com/growfin/document_generation/exception/DocumentGenerationPublishException.java`, and `src/test/java/com/growfin/document_generation/service/DocumentGenerationProducerTest.java`. Modified `src/main/java/com/growfin/document_generation/config/RabbitMqConfig.java` to expose the existing topology names and register JSON conversion. Updated `README.md` and this log. Docker Compose and `.env` were not modified.
- **Testing performed and actual results:** Ran `.\mvnw.cmd clean test` with Java 27.0.1.1. Maven compiled 29 main source files and 8 test source files. **25 tests ran: 24 passed, 0 failures, 1 error.** All 3 new producer tests passed. The existing `DocumentGenerationApplicationTests.contextLoads` errored because MySQL rejected `root@localhost` authentication. Maven reported **BUILD FAILURE** from this existing context-load error. No RabbitMQ broker integration test or consumer test was run.
- **Challenges and solutions:** Producer unit tests passed, including the RabbitTemplate failure path. Full-suite verification remains blocked by the local MySQL authentication error in this execution environment; no credentials were included in project files or logs.
- **Git commit reference:** None.
- **Next day's plan:** Implement a RabbitMQ consumer and worker in a separate phase.
