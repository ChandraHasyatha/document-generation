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

- **Implemented:** Define invoice and certificate template types and persist template content.
- **Implemented:** Create, list, read by ID, update, and delete templates through REST endpoints.
- **Implemented:** Preview saved templates as PDFs and validate sample JSON in the frontend.
- **Implemented:** Render template placeholders and generate PDFs from supplied JSON data.
- **Implemented:** Store generated PDFs through `DocumentStorage`, using SeaweedFS S3-compatible storage by default and an explicit local filesystem profile for development/tests.
- **Implemented:** Publish and consume RabbitMQ document-generation jobs; the worker renders stored requests, stores PDFs through `DocumentStorage`, and updates document lifecycle state.
- **In progress:** React screens and API integration are implemented in source. Mantine and Tabler dependencies are pinned in the manifest/lockfile and TypeScript imports/callbacks have been corrected; build, test, and audit verification is pending because the npm registry could not be resolved in this environment.
- **Implemented:** Protect API routes with stateless HS256 JWT authentication; expose a configured credential login endpoint.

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
| Messaging and storage | RabbitMQ, SeaweedFS S3 API, local filesystem profile | Async worker and SeaweedFS upload/read/delete verified locally |
| Security | Spring Security OAuth2 Resource Server, signed JWT | JWT login and validation implemented for `/api/**`; only `/api/auth/login` and `/actuator/health` are public |
| Frontend | React, TypeScript, Vite, Mantine, React Router, TanStack Query, Axios | Production build passes; 5 Vitest tests pass |
| Delivery | Git/GitHub, Docker Compose, GitHub Actions, Jenkins, AWS | Local service Compose config present; application image and CI/CD planned |

## Architecture overview

The architecture has a React client calling a Spring Boot REST API. Spring Security issues and validates stateless HS256 JWTs; the React client sends bearer tokens to all API calls. Spring Data JPA persists template content and document request state in MySQL. The synchronous PDF endpoint uses a Mustache-style `TemplateRenderer`, then the separate Flying Saucer/OpenPDF `PdfRenderer`, and returns PDF bytes directly. The asynchronous worker consumes RabbitMQ job messages, claims a persisted document with a short conditional status update, loads its template and original JSON data, renders outside a database transaction, counts pages from PDF bytes with OpenPDF, stores the file through `DocumentStorage`, and marks the row `READY`. The default `seaweedfs` profile uses the S3-compatible gateway; an explicit `local-storage` profile uses the local filesystem adapter. Both implement upload, read, and delete through the same interface. RabbitMQ retries and dead-letter routing remain in place. A live SeaweedFS test verified upload, byte-identical download, delete, and post-delete 404 behavior.

**Implemented today:** the Spring Boot Maven project, template and document entities/repositories, template CRUD API, synchronous PDF generation, document creation/history/details/download APIs, RabbitMQ topology/producer/consumer, asynchronous PDF worker, and stateless JWT authentication. The worker uses Mustache rendering, Flying Saucer/OpenPDF rendering and page counting, and `DocumentStorage`. The default SeaweedFS S3 adapter supports upload/read/delete and bucket provisioning; local filesystem storage is selectable with the `local-storage` profile. A live SeaweedFS test verified bucket access, a generated PDF upload, PDF metadata, byte-identical download, deletion, and a 404 read after deletion. Failed processing marks a document `FAILED` and propagates the error into the existing bounded retry/dead-letter handling. The React/Vite frontend covers dashboard metrics, template CRUD/preview, generation, history, details, download, and JWT login. Its latest frontend suite passed 9 tests and its production build succeeded.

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
frontend/       # React/TypeScript Vite app: pages, API clients, shared components, and tests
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
| `GET /api/documents` | Returns paginated document history, newest first; supports `page`, `size`, `status`, and `templateId`; `200 OK` |
| `GET /api/documents/{id}` | Returns document lifecycle and PDF metadata; `200 OK`, or `404 Not Found` |
| `GET /api/documents/{id}/download` | Downloads the generated PDF for a `READY` document as an attachment; `application/pdf` |

The document creation endpoint requires a positive `templateId` and a non-empty JSON object in `data`. It returns `404 Not Found` when the template does not exist. On a reported RabbitMQ publish failure, the persisted row is changed to `FAILED` with an error and finish time, and the API returns `503 Service Unavailable`. The worker reads the database document ID from message metadata, atomically claims only `QUEUED` or retryable `FAILED` rows, and skips duplicate deliveries for rows already `RENDERING` or `READY`. It marks processing failures `FAILED` and rethrows them so RabbitMQ's bounded retry/dead-letter path applies. Generated files use a deterministic `documents/{id}.pdf` key, so retries replace the same file rather than creating a second key. The default storage adapter is SeaweedFS S3-compatible storage; `local-storage` remains available as an explicit profile. Page count is read from generated PDF bytes with OpenPDF. The synchronous PDF endpoint remains unchanged. Every API route other than `POST /api/auth/login` requires a valid JWT. Database transactions cover only claim and status updates, not rendering or storage. MySQL and RabbitMQ do not share an atomic transaction; there is no transactional outbox or broker-confirmed exactly-once delivery. Additional initial design proposals are in [docs/design.md](docs/design.md).

Document details are returned as a DTO containing the document and template IDs, status, timestamps, PDF byte size and page count. `lastError` is omitted unless a failure populated it. The download route serves bytes only for `READY` documents; other statuses return `409 Conflict` without accessing storage. A missing document or missing stored object returns `404 Not Found`; a storage outage returns `503 Service Unavailable`.

### Document history

`GET /api/documents` accepts zero-based pagination (`page` defaults to `0`, `size` defaults to `20`, and `size` must be between `1` and `100`). Optional filters are `status` (`QUEUED`, `RENDERING`, `READY`, or `FAILED`) and positive `templateId`. Results are ordered by `createdAt` descending. Invalid query values return `400 Bad Request`. A valid bearer JWT is required.

```http
GET /api/documents?page=0&size=10&status=READY&templateId=1
```

```json
{
  "content": [
    {
      "id": 42,
      "templateId": 1,
      "status": "READY",
      "fileKey": "documents/42.pdf",
      "sizeBytes": 18432,
      "pages": 1,
      "lastError": null,
      "createdAt": "2026-12-30T12:15:00",
      "finishedAt": "2026-12-30T12:15:03"
    }
  ],
  "currentPage": 0,
  "pageSize": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

### Document details and PDF download

```http
GET /api/documents/42
```

```json
{
  "id": 42,
  "templateId": 1,
  "status": "READY",
  "createdAt": "2026-12-30T12:15:00",
  "finishedAt": "2026-12-30T12:15:03",
  "sizeBytes": 18432,
  "pages": 1
}
```

Download the ready output with `GET /api/documents/42/download`. The response is `200 OK`, `Content-Type: application/pdf`, and an attachment named `document-42.pdf`. A document that is not `READY` returns `409 Conflict`.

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
5. The application’s default Spring profile is `seaweedfs`. Set `SEAWEEDFS_ENDPOINT`, `SEAWEEDFS_ACCESS_KEY_ID`, `SEAWEEDFS_SECRET_ACCESS_KEY`, `SEAWEEDFS_REGION`, and `SEAWEEDFS_BUCKET` in the environment used to launch Spring Boot. Compose’s `.env` file supplies values to containers but does not automatically export them to a separate PowerShell process. The S3 adapter checks the configured bucket and creates it if SeaweedFS returns 404; other startup failures are surfaced and do not switch storage backends.
6. Stop the services with `docker compose down`. This keeps named-volume data. `docker compose down --volumes` also removes the stored data.

The compose configuration was validated with `docker compose --env-file .env.example config --quiet`. The user verified in a VS Code PowerShell terminal that RabbitMQ was Up and healthy, SeaweedFS was Up and running, both services logged successful startup, and both images pulled successfully.

The application reads RabbitMQ connection settings from `RABBITMQ_HOST` (defaults to `localhost`), `RABBITMQ_PORT` (defaults to `5672`), `RABBITMQ_DEFAULT_USER`, and `RABBITMQ_DEFAULT_PASS`. Make these variables available to Spring Boot; Compose’s `.env` file is not automatically exported to a separate PowerShell process. The durable exchange, queue, and routing key are `document-generation.exchange`, `document-generation.queue`, and `document-generation.generate`. Messages carry a UUID job ID, template ID, request timestamp, and small metadata map; the database document ID is `metadata.documentId`, and PDF bytes are not sent through RabbitMQ. The consumer delegates to the worker. Conditional updates transition `QUEUED` → `RENDERING` → `READY` or `FAILED`; RabbitMQ retries can transition `FAILED` back to `RENDERING`. Deliveries for `RENDERING` or `READY` are skipped, and failures propagate through the configured retry and dead-letter handling. The `seaweedfs` Spring profile is the default and uses the AWS SDK for Java 2.x S3 client with endpoint override, path-style requests, environment credentials, a configured region, and bucket name. The `local-storage` profile selects `LocalFileDocumentStorage` explicitly. No silent fallback occurs. The adapter supports PDF upload, read, and delete with stable keys. The synchronous PDF endpoint is unchanged and remains covered by service and renderer tests.

The SeaweedFS gateway endpoint is `http://localhost:8333` for this Compose setup. SeaweedFS documents environment-provided AWS credentials for mini mode; the AWS SDK endpoint override is configured with path-style access for S3-compatible gateways. See the [SeaweedFS mini quick start](https://github.com/seaweedfs/seaweedfs/wiki/Quick-Start-with-weed-mini) and [AWS SDK endpoint configuration](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/endpoint-config.html).

The optional live storage test is disabled during the normal suite. To run it against a started local SeaweedFS instance, set `SEAWEEDFS_INTEGRATION_TEST=true` and all required `SEAWEEDFS_*` variables in the Maven process environment, then run `.\mvnw.cmd -Dtest=SeaweedFsStorageIntegrationTest test`. It generates a real PDF, checks bucket access, uploads the file, verifies content type and byte length, downloads and compares the bytes, then deletes the object and verifies a 404 on a subsequent read. This live check passed against the local service at `http://localhost:8333`.

### Spring Boot application

1. Create a MySQL database named `document_generation`.
2. Set `DB_PASSWORD` in the shell/environment used to launch the application. Do not put the password in source control.
3. Confirm the configured URL and username in `src/main/resources/application.properties` match the local MySQL setup. The current properties expect MySQL at `localhost:3306` and username `root`.
4. From the project root, compile with `./mvnw.cmd compile` on Windows or `./mvnw compile` on Unix-like systems.

### React frontend

The Vite application is under `frontend/`. Mantine core, hooks, and notifications use the compatible `8.3.18` line, with Tabler icons `3.64.0`. Copy `frontend/.env.example` to `frontend/.env` when the backend is not at `http://localhost:8080`, then set `VITE_BACKEND_URL` to the backend origin. The Vite development server proxies `/api` to this origin, so local development does not require a CORS change. Start the UI with `cd frontend`, `npm ci`, and `npm run dev`. Run `npm test` for the Vitest checks and `npm run build` for the TypeScript and production build. The shared Vitest setup provides `matchMedia`, `ResizeObserver`, and `scrollIntoView` browser API mocks for jsdom. Latest verification: `npm test` passed all 5 tests; `npm run build` completed successfully.

The backend exposes `POST /api/auth/login` with JSON `{ "username": "…", "password": "…" }`. A successful response is `{ "accessToken": "<signed JWT>", "tokenType": "Bearer", "expiresInSeconds": 900 }` (the duration is configurable). The token uses HS256, with `iss=document-generation`, the configured username as `sub`, `iat`, `exp`, and `scope=documents`. Send it as `Authorization: Bearer <accessToken>` for every API request. `/api/auth/login` and `/actuator/health` are public; all other routes, including template APIs, require a valid token. Missing, invalid, and expired tokens return JSON `401`; authorization failures return JSON `403`.

Set `APP_AUTH_USERNAME`, `APP_AUTH_PASSWORD`, and `APP_JWT_SECRET_BASE64` in the Spring Boot process environment. `APP_JWT_SECRET_BASE64` must decode to at least 32 random bytes. `APP_JWT_ACCESS_TOKEN_TTL` is optional and defaults to `PT15M`. The app fails startup when credentials or a valid signing secret are missing. For local Windows PowerShell development, set the username and password in the current process and generate a signing secret without printing it:

```powershell
$env:APP_AUTH_USERNAME = Read-Host 'Application username'
$securePassword = Read-Host 'Application password' -AsSecureString
$env:APP_AUTH_PASSWORD = [System.Net.NetworkCredential]::new('', $securePassword).Password
$jwtSecretBytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($jwtSecretBytes)
$env:APP_JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtSecretBytes)
$env:APP_JWT_ACCESS_TOKEN_TTL = 'PT15M'
```

The configured account is a single application-level credential held by an in-memory Spring Security user service; this milestone does not add user registration, a user database, refresh tokens, or role-based application endpoints. The frontend keeps the access token in memory only (not browser storage), clears it on expiry or `401`, and opens sign-in again. A page refresh requires signing in again. The `.env.example` lists variable names with blank credential values; never copy real secrets into source control.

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
- [x] React frontend in `frontend/` (dashboard, template management and preview, generation, history, details, PDF download, and JWT sign-in); latest `npm test` passed 9 tests and `npm run build` succeeded.
- [x] Local Docker Compose configuration for RabbitMQ and SeaweedFS; Compose config validation succeeded.
- [x] Container runtime verification reported by the user: RabbitMQ Up and healthy; SeaweedFS Up and running; successful startup logs and image pulls.
- [x] RabbitMQ AMQP dependency, environment-based connection settings, and durable queue/exchange/binding configuration.
- [x] RabbitMQ producer service and Mockito tests for publishing and failure handling.
- [x] RabbitMQ consumer delegates document messages to the asynchronous PDF worker; bounded retries and durable dead-letter routing remain configured.
- [x] Asynchronous worker renders stored template/data, reads the actual PDF page count, stores output through `DocumentStorage`, and updates document status and metadata.
- [x] SeaweedFS is the default S3-compatible storage adapter; the local filesystem adapter remains available with the `local-storage` profile.
- [x] Document persistence foundation: `Document` entity, `DocumentStatus` lifecycle enum, and `DocumentRepository`. Request data is mapped as a MySQL 8 JSON column; repository persistence and nested JSON round-trip are covered with H2.
- [x] `POST /api/documents` validates requests and templates, persists a queued document, and publishes one RabbitMQ message; reported publish failures mark the persisted row `FAILED`.
- [x] `GET /api/documents` returns DTO-based history with pagination, status/template filters, newest-first ordering, and invalid-query responses.
- [x] `GET /api/documents/{id}` returns document metadata as a DTO; `GET /api/documents/{id}/download` serves ready PDFs through `DocumentStorage`.
- [x] Document creation unit, validation, and H2-backed integration tests.
- [x] Latest full Maven suite: 65 tests, 0 failures, 0 errors, 1 optional integration test skipped; BUILD SUCCESS.
- [x] Asynchronous worker unit tests cover state transitions, rendering/storage failures, and duplicate deliveries.
- [x] SeaweedFS S3-compatible storage adapter with mocked upload/read/delete and bucket provisioning tests.
- [x] Actual SeaweedFS bucket access and PDF upload/read/delete verification via the opt-in integration test.
- [ ] Live RabbitMQ integration verification.
- [x] JWT login/token API and JWT protection for API routes, with `/api/auth/login` and `/actuator/health` public.
- [ ] Application container image and CI/CD.
- [ ] AWS deployment and verification.
- [x] GitHub repository initialized and project commits pushed.

Latest recorded Git commit: `706f1c7`.
