# Document Generation (PDF)

Growfin capstone project for creating reusable document templates and generating PDF documents from structured data.

## Problem statement

Businesses often prepare invoices, certificates, and similar documents by hand or with one-off scripts. This project aims to provide a consistent application for defining HTML/CSS templates, supplying data, and generating downloadable PDFs.

## Objectives

- Build a maintainable Spring Boot backend and React/TypeScript frontend.
- Store reusable document templates in MySQL.
- Render supplied data into PDF documents.
- Keep generated files in object storage and support asynchronous work as the project grows.
- Secure application APIs and provide repeatable local and deployment workflows.

## Requirements

### Functional

- **In progress:** Define invoice and certificate template types and persist template content.
- **Implemented:** Create, list, read by ID, update, and delete templates through REST endpoints.
- **Planned:** Preview templates and validate their sample data.
- **Implemented:** Render template placeholders and generate PDFs from supplied JSON data.
- **Implemented:** Store generated PDFs through a `DocumentStorage` interface backed by local atomic filesystem writes.
- **Implemented:** Publish and consume RabbitMQ document-generation jobs; the worker renders stored requests, stores PDFs locally, and updates document lifecycle state.
- **Planned:** Authenticate users and authorize protected operations with Spring Security and JWT.

### Non-functional

- Maintain a layered backend with clear responsibilities.
- Validate inputs and return useful errors.
- Avoid committing credentials; provide secrets through environment variables.
- Support repeatable builds and containerized local dependencies.
- Design PDF generation and storage so work can scale independently.

## Technology stack

| Area | Technology | Status |
| --- | --- | --- |
| Backend | Java 27, Spring Boot 4.2.1, Maven | Project initialized |
| Persistence | Spring Data JPA, MySQL | Template CRUD manually verified against MySQL |
| Rendering | Mustache-style renderer, Flying Saucer 10.8.0 / OpenPDF | Engine implemented; XHTML and CSS 2.1 based |
| Messaging and storage | RabbitMQ, local filesystem; SeaweedFS available locally | Producer and asynchronous PDF worker implemented; SeaweedFS object-storage adapter not implemented |
| Security | Spring Security, JWT | Spring Security dependency present; JWT flow planned |
| Frontend | React, TypeScript, HTML, CSS | Planned |
| Delivery | Git/GitHub, Docker Compose, GitHub Actions, Jenkins, AWS | Local service Compose config present; application image and CI/CD planned |

## Architecture overview

The intended architecture has a React client calling a Spring Boot REST API. Spring Data JPA persists template content and document request state in MySQL. The synchronous PDF endpoint uses a Mustache-style `TemplateRenderer`, then the separate Flying Saucer/OpenPDF `PdfRenderer`, and returns PDF bytes directly. The asynchronous worker consumes RabbitMQ job messages, claims a persisted document with a short conditional status update, loads its template and original JSON data, renders outside a database transaction, counts pages from PDF bytes with OpenPDF, stores the file through `DocumentStorage`, and marks the row `READY`. The current storage adapter writes to local disk using stable document keys; SeaweedFS, MinIO, or another S3-compatible adapter can implement the same interface later. RabbitMQ retries and dead-letter routing remain in place. The synchronous PDF endpoint is unchanged. JWT protection remains planned. SeaweedFS is the current local S3-compatible alternative; MinIO is not part of this setup.

**Implemented today:** the Spring Boot Maven project, template and document entities/repositories, template CRUD API, synchronous PDF generation, document creation API, RabbitMQ topology/producer/consumer, and asynchronous PDF worker. The worker uses Mustache rendering, Flying Saucer/OpenPDF rendering and page counting, a `DocumentStorage` interface, and a local filesystem adapter. Failed processing marks a document `FAILED` and propagates the error into the existing bounded retry/dead-letter handling. RabbitMQ and SeaweedFS local Docker infrastructure is configured, but the application does not yet call SeaweedFS. The frontend, S3-compatible storage adapter, and JWT workflow remain planned.

## Folder structure

```text
src/main/java/com/growfin/document_generation/
  config/       # application configuration (planned)
  controller/   # REST endpoints; template CRUD implemented
  dto/          # API request/response models and JSON sample validation
  entity/       # JPA entities; DocTemplate and TemplateType implemented
  exception/    # API error responses and global exception handling
  integration/  # Flying Saucer/OpenPDF adapter
  repository/   # Spring Data JPA repositories; DocTemplateRepository implemented
  service/      # template and PDF use cases; renderer interfaces and Mustache implementation
src/main/resources/
  application.properties
  static/       # Spring static assets (currently empty)
  templates/    # server-side templates (currently empty)
frontend/       # React/TypeScript app (planned; not present yet)
docs/design.md  # initial system design
```

## Database overview

MySQL database `document_generation` is configured in `src/main/resources/application.properties`; Hibernate schema update is enabled. The `doc_templates` table stores `DocTemplate` records: unique name, enum type, HTML, CSS, sample JSON text, and creation/update timestamps. Template CRUD was manually verified against MySQL; the final verified table record count was **1**. The `documents` table stores each generation request, its template, JSON input, lifecycle status, and future output metadata. User accounts remain planned.

## API overview

Template management is implemented at `/api/templates`. Requests and responses use DTOs; template names must be unique, type must be `INVOICE` or `CERTIFICATE`, HTML and sample data are required, CSS may be an empty string, and sample data must be a JSON object.

| Method and path | Result |
| --- | --- |
| `POST /api/templates` | Creates a template; `201 Created` with response body and `Location` header |
| `GET /api/templates` | Lists templates; `200 OK` |
| `GET /api/templates/{id}` | Returns a template; `200 OK` |
| `PUT /api/templates/{id}` | Replaces template fields; `200 OK` |
| `DELETE /api/templates/{id}` | Deletes a template; `204 No Content` |
| `POST /api/templates/{id}/pdf` | Renders the stored template with a JSON object request body and returns `application/pdf` |
| `POST /api/documents` | Accepts `{ "templateId": 1, "data": { ... } }`, persists a `QUEUED` document, and publishes a job; `202 Accepted` with document ID and status |

The document creation endpoint requires a positive `templateId` and a non-empty JSON object in `data`. It returns `404 Not Found` when the template does not exist. On a reported RabbitMQ publish failure, the persisted row is changed to `FAILED` with an error and finish time, and the API returns `503 Service Unavailable`. The worker reads the database document ID from message metadata, atomically claims only `QUEUED` or retryable `FAILED` rows, and skips duplicate deliveries for rows already `RENDERING` or `READY`. It marks processing failures `FAILED` and rethrows them so RabbitMQ's bounded retry/dead-letter path applies. Generated files use a deterministic `documents/{id}.pdf` key, so retries replace the same file rather than creating a second key. The configured local directory is `DOCUMENT_STORAGE_DIRECTORY` (default `./storage`); no SeaweedFS API call has been implemented or verified. Page count is read from generated PDF bytes with OpenPDF. The synchronous PDF endpoint remains unchanged. Template routes are public; other routes, including `/api/documents`, follow the existing authenticated security policy. Database transactions cover only claim and status updates, not rendering or storage. MySQL and RabbitMQ do not share an atomic transaction; there is no transactional outbox or broker-confirmed exactly-once delivery. Additional initial design proposals are in [docs/design.md](docs/design.md).

## Local setup

Prerequisites: Docker Desktop with Docker Compose, a compatible JDK (the project currently declares Java 27), Maven or the included Maven wrapper, and MySQL.

### RabbitMQ and SeaweedFS

The root `docker-compose.yml` provides local RabbitMQ and SeaweedFS services on a dedicated `document-generation-network`. RabbitMQ exposes AMQP on `localhost:5672` and its management dashboard on `http://localhost:15672`. SeaweedFS runs in single-node mini mode and exposes its S3-compatible API on `http://localhost:8333`. Both services use named volumes (`rabbitmq_data` and `seaweedfs_data`) so their data persists across container recreation. SeaweedFS is the local S3-compatible alternative in this setup; MinIO is not configured.

1. Copy `.env.example` to `.env` and replace the example values with local credentials. Do not commit `.env` or place credentials in application source files.
   - Windows PowerShell: `Copy-Item .env.example .env`
   - macOS/Linux: `cp .env.example .env`
2. Start the infrastructure from the project root with `docker compose up -d`.
3. Check service state with `docker compose ps`. RabbitMQ should report healthy after its health check succeeds.
4. Open the RabbitMQ dashboard at `http://localhost:15672` and sign in with the `RABBITMQ_DEFAULT_USER` and `RABBITMQ_DEFAULT_PASS` values from `.env`.
5. Configure an S3 client to use `http://localhost:8333` with `SEAWEEDFS_ACCESS_KEY_ID` and `SEAWEEDFS_SECRET_ACCESS_KEY` from `.env`. Create the bucket required by the client before uploading objects; the `document-generation` bucket name may be used for local development.
6. Stop the services with `docker compose down`. This keeps named-volume data. `docker compose down --volumes` also removes the stored data.

The compose configuration was validated with `docker compose --env-file .env.example config --quiet`. The user verified in a VS Code PowerShell terminal that RabbitMQ was Up and healthy, SeaweedFS was Up and running, both services logged successful startup, and both images pulled successfully.

The application reads RabbitMQ connection settings from `RABBITMQ_HOST` (defaults to `localhost`), `RABBITMQ_PORT` (defaults to `5672`), `RABBITMQ_DEFAULT_USER`, and `RABBITMQ_DEFAULT_PASS`. Make these variables available to the Spring Boot process environment; Docker Compose's `.env` file is used by Compose and is not automatically exported to a separate PowerShell process. The configured durable direct exchange is `document-generation.exchange`, the durable queue is `document-generation.queue`, and the binding routing key is `document-generation.generate`. `DocumentGenerationProducer` publishes a JSON message containing a UUID job ID, template ID, request timestamp, and small metadata map; the document database ID is passed in `metadata.documentId`, and no PDF bytes are placed in the message. `DocumentGenerationConsumer` delegates to the worker. The worker uses conditional database updates to transition `QUEUED` → `RENDERING` → `READY` or `FAILED`; RabbitMQ redelivery may transition `FAILED` back to `RENDERING`. Deliveries for `RENDERING` or `READY` are skipped to avoid duplicate rendering, and failures are propagated so Spring AMQP retries up to three times before republishing to `document-generation.dead-letter.queue`; rejected messages are not requeued. Storage currently writes files under `DOCUMENT_STORAGE_DIRECTORY` (default `./storage`) and is not connected to SeaweedFS. The synchronous PDF endpoint is unchanged and remains covered by its service and renderer tests.

### Spring Boot application

1. Create a MySQL database named `document_generation`.
2. Set `DB_PASSWORD` in the shell/environment used to launch the application. Do not put the password in source control.
3. Confirm the configured URL and username in `src/main/resources/application.properties` match the local MySQL setup. The current properties expect MySQL at `localhost:3306` and username `root`.
4. From the project root, compile with `./mvnw.cmd compile` on Windows or `./mvnw compile` on Unix-like systems.

## Running

With MySQL available and `DB_PASSWORD` set, run `./mvnw.cmd spring-boot:run` on Windows or `./mvnw spring-boot:run` on Unix-like systems. The configured application uses port 8080 by default. Startup and database connectivity depend on the local MySQL service and credentials.

## Testing

Run `./mvnw.cmd clean test` on Windows or `./mvnw clean test` on Unix-like systems. The latest run with Java 27.0.1.1 executed **28 tests: 28 passed, 0 failures, 0 errors; BUILD SUCCESS**. Consumer unit tests use Mockito to verify template lookup, propagation of processing failures, and invalid-message handling; producer unit tests verify publishing and error handling. `DocumentGenerationApplicationTests.contextLoads` uses an in-memory H2 database and disables listener auto-start so the normal test suite does not require external MySQL or RabbitMQ services. These are unit/context tests only: no live RabbitMQ broker integration or asynchronous PDF generation/storage was tested.

## Docker and CI/CD

Docker Compose infrastructure for local RabbitMQ and SeaweedFS is present. A container image for the Spring Boot application, GitHub Actions, and Jenkins pipelines are **planned**. The intended pipeline will compile and test on changes, build a container image, and publish/deploy it using secrets managed by the CI environment.

## AWS deployment plan

**Planned:** deploy the Spring Boot API and generation worker as container workloads (for example, ECS), use managed MySQL (RDS), managed RabbitMQ (Amazon MQ), and S3-compatible object storage. Put secrets in AWS Secrets Manager or Parameter Store, serve the frontend through a static hosting/CDN setup, and configure TLS, logs, health checks, backups, and least-privilege IAM. This deployment has not been provisioned or tested.

## Progress checklist

- [x] Spring Boot Maven project initialized.
- [x] MySQL connection properties configured (credentials supplied at runtime).
- [x] Backend package structure created.
- [x] `DocTemplate` entity and `TemplateType` enum implemented.
- [x] Project documentation created (`README.md`, `DAILY_LOG.md`, `AI_LOG.md`, and `docs/design.md`).
- [x] Local `clean compile` completed successfully with Java 27.0.1.1 and Maven 3.10.2.
- [x] Template repository, service, DTO validation, CRUD API, and global error handling.
- [x] Template CRUD manually verified in Postman and MySQL (`document_generation.doc_templates`; final record count: 1).
- [x] Mustache-style rendering and synchronous Flying Saucer/OpenPDF PDF generation engine.
- [x] Day 5 complete Maven test suite: 22 passed, 0 failures, 0 errors; BUILD SUCCESS.
- [x] RabbitMQ configuration tests: 3 passed, verifying durable queue, direct exchange, and routing-key binding.
- [ ] React/TypeScript frontend.
- [x] Local Docker Compose configuration for RabbitMQ and SeaweedFS; Compose config validation succeeded.
- [x] Container runtime verification reported by the user: RabbitMQ Up and healthy; SeaweedFS Up and running; successful startup logs and image pulls.
- [x] RabbitMQ AMQP dependency, environment-based connection settings, and durable queue/exchange/binding configuration.
- [x] RabbitMQ producer service and Mockito tests for publishing and failure handling.
- [x] RabbitMQ consumer delegates document messages to the asynchronous PDF worker; bounded retries and durable dead-letter routing remain configured.
- [x] Asynchronous worker renders stored template/data, reads the actual PDF page count, stores output through `DocumentStorage`, and updates document status and metadata.
- [x] Local filesystem storage adapter uses deterministic per-document keys and atomic file replacement; SeaweedFS has not been connected to the application.
- [x] Document persistence foundation: `Document` entity, `DocumentStatus` lifecycle enum, and `DocumentRepository`. Request data is mapped as a MySQL 8 JSON column; repository persistence and nested JSON round-trip are covered with H2.
- [x] `POST /api/documents` validates requests and templates, persists a queued document, and publishes one RabbitMQ message; reported publish failures mark the persisted row `FAILED`.
- [x] Document creation unit, validation, and H2-backed integration tests.
- [x] Latest full Maven suite: 46 passed, 0 failures, 0 errors; BUILD SUCCESS.
- [x] Asynchronous worker unit tests cover state transitions, rendering/storage failures, and duplicate deliveries.
- [ ] Live RabbitMQ integration verification and SeaweedFS/S3-compatible application storage integration.
- [ ] Security/JWT flow.
- [ ] Application container image and CI/CD.
- [ ] AWS deployment and verification.
- [x] GitHub repository initialized and project commits pushed.

Latest recorded Git commit: `706f1c7`.
