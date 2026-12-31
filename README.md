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
- **Implemented:** Create immutable template versions and capture a full template snapshot with every new document so queued rendering uses the original content.
- **Implemented:** Validate template HTML as well-formed XHTML and check Mustache placeholders against sample/request JSON, including nested values and repeated items. Optional placeholders can be declared with `{{! optional: customer.nickname }}`.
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
| Rendering | Mustache-style renderer, Flying Saucer 10.8.0 / OpenPDF | XHTML and placeholder validation runs before save and render |
| Messaging and storage | RabbitMQ, SeaweedFS S3 API, local filesystem profile | Async worker and SeaweedFS upload/read/delete verified locally |
| Security | Spring Security OAuth2 Resource Server, signed JWT | JWT login and validation implemented for `/api/**`; only `/api/auth/login` and `/actuator/health` are public |
| Frontend | React, TypeScript, Vite, Mantine, React Router, TanStack Query, Axios | Production build passes; 15 Vitest tests pass |
| Delivery | Git/GitHub, Docker Compose, GitHub Actions, Jenkins, AWS | Local service Compose config present; application image and CI/CD planned |

## Architecture overview

The architecture has a React client calling a Spring Boot REST API. Spring Security issues and validates stateless HS256 JWTs; the React client sends bearer tokens to all API calls. Template edits append an immutable `DocTemplateVersion` row and advance the template's current version number. Each new document stores its request JSON, version reference, and a JSON copy of the version's name, type, HTML, CSS, sample data, and capture time before the queue message is published. The asynchronous worker renders from that saved snapshot rather than mutable template content. Spring Data JPA persists this state in MySQL. The synchronous PDF endpoint uses a Mustache-style `TemplateRenderer`, then the separate Flying Saucer/OpenPDF `PdfRenderer`, and returns PDF bytes directly. The worker counts pages from PDF bytes with OpenPDF, stores the file through `DocumentStorage`, and marks the row `READY`. The default `seaweedfs` profile uses the S3-compatible gateway; an explicit `local-storage` profile uses the local filesystem adapter. Both implement upload, read, and delete through the same interface. RabbitMQ retries and dead-letter routing remain in place. A live SeaweedFS test verified upload, byte-identical download, delete, and post-delete 404 behavior.

**Implemented today:** the Spring Boot Maven project, template and document entities/repositories, immutable template versions and per-document snapshots, template CRUD API, synchronous PDF generation, draft and saved-template previews, document creation/history/details/download APIs, RabbitMQ topology/producer/consumer, asynchronous PDF worker, and stateless JWT authentication. The worker uses Mustache rendering, Flying Saucer/OpenPDF rendering and page counting, and `DocumentStorage`. The default SeaweedFS S3 adapter supports upload/read/delete and bucket provisioning; local filesystem storage is selectable with the `local-storage` profile. A live SeaweedFS test verified bucket access, a generated PDF upload, PDF metadata, byte-identical download, deletion, and a 404 read after deletion. Failed processing marks a document `FAILED` and propagates the error into the existing bounded retry/dead-letter handling. The React/Vite frontend covers dashboard metrics, template CRUD/preview, generation, history, details, download, and JWT login. Its frontend suite has 15 passing tests and its production build succeeds.

### Template validation

The backend parses template HTML with a secure XML parser before template creation/update and before saved-template previews, document queueing, and worker rendering. Markup must be well-formed XHTML (including a single root element and closed tags); validation errors return HTTP 400 as the normal `ApiError` JSON shape, with line/column details when the parser reports them and no stack trace. The shared Mustache validation checks nested properties and values in each item of repeating sections against sample data at save time and against request data before queueing/rendering. A missing section value is reported as missing; an empty array is valid and has no item fields to inspect. Declare an intentionally optional value in an ignored Mustache comment, for example `{{! optional: customer.nickname }}`. Optional declarations are global to that template. The renderer’s existing nested lookup and repeating-section behavior is retained.

The template editor provides separate HTML and CSS text editors in a responsive two-column desktop layout and one column on narrow screens. Sample JSON is parsed on every edit, can be formatted with the **Format JSON** action, and blocks template save while malformed or not an object. The live PDF preview waits 600 ms after edits, then posts the unsaved XHTML/CSS/data to `POST /api/templates/preview/pdf` through the shared JWT-authenticated Axios client. Its request body has `html`, `css`, and `data` only; it needs no template ID. The backend constrains the saved-preview route to numeric IDs (`POST /api/templates/{id}/pdf`) so the literal `preview` segment cannot be converted to an ID. Draft preview uses the shared XHTML and placeholder validator and returns an inline PDF; it performs no template persistence or version creation. The saved-template preview action remains available from the template list.

## Folder structure

```text
src/main/java/com/growfin/document_generation/
  config/       # application configuration (planned)
  controller/   # REST endpoints; template CRUD implemented
  dto/          # API request/response models and JSON sample validation
  entity/       # JPA entities; templates, immutable template versions, and documents
  exception/    # API error responses and global exception handling
  integration/  # Flying Saucer/OpenPDF adapter
  repository/   # Spring Data JPA repositories for templates, versions, and documents
  service/      # template/version/document use cases; renderer interfaces and implementations
src/main/resources/
  application.properties
  static/       # Spring static assets (currently empty)
  templates/    # server-side templates (currently empty)
frontend/       # React/TypeScript Vite app: pages, API clients, shared components, and tests
docs/design.md  # initial system design
```

## Database overview

MySQL database `document_generation` is configured in `src/main/resources/application.properties`; Hibernate schema update is enabled. The `doc_templates` table stores mutable current template fields and `current_version_number`. `doc_template_versions` stores append-only HTML/CSS/sample-data/type/name snapshots with a unique `(template_id, version_number)` constraint. The `documents` table stores request JSON, the version foreign key, and a JSON `template_snapshot` used by the worker. Existing template CRUD was manually verified against MySQL; the earlier final verified table record count was **1**.

The project currently uses Hibernate `ddl-auto=update` rather than Flyway or Liquibase. For an existing MySQL database, back up the database, stop the application, and run `src/main/resources/db/manual/001_template_versions_and_document_snapshots.sql` before restarting the updated app. The script is safe to rerun; it adds schema pieces as needed, creates version 1 from each template's current content, advances the current-version pointer, and snapshots existing documents without deleting rows. Old documents cannot be reconstructed to the exact template that existed when originally queued if that content was overwritten before migration; the script captures the template state available at migration time. Existing stored PDF objects are untouched.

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
| `POST /api/templates/preview/pdf` | Renders unsaved `{ "html": "...", "css": "...", "data": { ... } }` as an inline PDF; does not save a template or create a version |
| `POST /api/documents` | Accepts `{ "templateId": 1, "data": { ... } }`, persists a `QUEUED` document, and publishes a job; `202 Accepted` with document ID and status |
| `GET /api/documents` | Returns paginated document history, newest first; supports `page`, `size`, `status`, `templateId`, `startDate`, and `endDate`; `200 OK` |
| `GET /api/documents/{id}` | Returns document lifecycle and PDF metadata; `200 OK`, or `404 Not Found` |
| `GET /api/documents/{id}/template-version` | Returns the exact template snapshot captured for that document |
| `GET /api/documents/{id}/download` | Downloads the generated PDF for a `READY` document as an attachment; `application/pdf` |

The document creation endpoint requires a positive `templateId` and a non-empty JSON object in `data`. It returns `404 Not Found` when the template does not exist. On a reported RabbitMQ publish failure, the persisted row is changed to `FAILED` with an error and finish time, and the API returns `503 Service Unavailable`. The worker reads the database document ID from message metadata, atomically claims only `QUEUED` or retryable `FAILED` rows, and skips duplicate deliveries for rows already `RENDERING` or `READY`. It marks processing failures `FAILED` and rethrows them so RabbitMQ's bounded retry/dead-letter path applies. Generated files use a deterministic `documents/{id}.pdf` key, so retries replace the same file rather than creating a second key. The default storage adapter is SeaweedFS S3-compatible storage; `local-storage` remains available as an explicit profile. Page count is read from generated PDF bytes with OpenPDF. The synchronous PDF endpoint remains unchanged. Every API route other than `POST /api/auth/login` requires a valid JWT. Database transactions cover only claim and status updates, not rendering or storage. MySQL and RabbitMQ do not share an atomic transaction; there is no transactional outbox or broker-confirmed exactly-once delivery. Additional initial design proposals are in [docs/design.md](docs/design.md).

`PUT /api/templates/{id}` appends the next immutable version and updates `current_version_number`; it does not update older version rows. `POST /api/documents` resolves the current version and stores its id and full snapshot in the document row before publishing. The worker reads the saved HTML/CSS from that snapshot, so a later template edit cannot change an already-queued document's rendering. Retrieve a document's captured content at `GET /api/documents/{id}/template-version`.

The H2 integration test creates a document from the initial **Professional Invoice** version, edits that template to create the next version, and verifies the document still reports the original version and content through `GET /api/documents/{id}/template-version`. Live verification of a particular stored document depends on the API and MySQL being reachable; when they are not running, this integration test verifies the behavior but cannot identify the live row's contents.

Document details are returned as a DTO containing the document and template IDs, status, timestamps, PDF byte size and page count. `lastError` is omitted unless a failure populated it. The download route serves bytes only for `READY` documents; other statuses return `409 Conflict` without accessing storage. A missing document or missing stored object returns `404 Not Found`; a storage outage returns `503 Service Unavailable`.

### Document history

`GET /api/documents` accepts zero-based pagination (`page` defaults to `0`, `size` defaults to `20`, and `size` must be between `1` and `100`). Optional filters are `status` (`QUEUED`, `RENDERING`, `READY`, or `FAILED`), positive `templateId`, and ISO calendar dates `startDate` / `endDate` (`YYYY-MM-DD`). Date bounds are inclusive by calendar day against `createdAt`; when both are supplied, `startDate` must not be after `endDate`. All filters can be combined, and results remain ordered by `createdAt` descending. Invalid or malformed query values return `400 Bad Request`. A valid bearer JWT is required.

```http
GET /api/documents?page=0&size=10&status=READY&templateId=1&startDate=2026-01-01&endDate=2026-01-31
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

The Vite application is under `frontend/`. Mantine core, hooks, and notifications use the compatible `8.3.18` line, with Tabler icons `3.64.0`. Copy `frontend/.env.example` to `frontend/.env` when the backend is not at `http://localhost:8080`, then set `VITE_BACKEND_URL` to the backend origin. The Vite development server proxies `/api` to this origin, so local development does not require a CORS change. Start the UI with `cd frontend`, `npm ci`, and `npm run dev`. Run `npm test` for the Vitest checks and `npm run build` for the TypeScript and production build. The shared Vitest setup provides browser API mocks for jsdom. Latest verification: `npm test` passed all 9 tests; `npm run build` completed successfully.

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

Run `./mvnw.cmd clean verify` on Windows or `./mvnw clean verify` on Unix-like systems. The latest complete backend run executed **171 tests: 168 passed, 0 failures, 0 errors, 3 skipped; BUILD SUCCESS**, on Java 27.0.1.1. The skipped tests are the optional live SeaweedFS integration test and the opt-in H2 and MySQL performance tests. Frontend `npm test`: **20 passed**; `npm run build`: **passed** with a non-blocking large-chunk advisory. This environment required a project-local temporary directory and a process-level Mockito Java agent because C: had no free space for JVM temporary files and Mockito self-attachment failed.

### Code coverage

JaCoCo 0.8.16 runs with Maven tests and creates HTML and XML reports during `verify`. Open `target/site/jacoco/index.html` for the navigable report; the XML report is at `target/site/jacoco/jacoco.xml`. The latest run measured **99.11% line coverage (1,111/1,121)** and **88.55% branch coverage (402/454)**. The report does not confirm 100% line coverage. No coverage threshold is enforced.

### Mutation testing

PIT 1.31.1 is configured for the service package only, with JUnit 5 test discovery through `pitest-junit5-plugin` 1.2.3. Configuration, DTO, entity, and other non-service packages are outside the mutation target. Run `./mvnw.cmd test-compile org.pitest:pitest-maven:1.31.1:mutationCoverage` on Windows or the equivalent `./mvnw` command on Unix-like systems. The HTML report is written to `target/pit-reports/index.html`. The latest Java 27 run examined 13 service classes and **317 mutations: 262 killed, 83% mutation coverage, 83% test strength (262/315)**. PIT reported 2 mutations with no coverage. No threshold is enforced.

JaCoCo's remaining uncovered source lines are:

- `LocalFileDocumentStorage.java`: 38, 47–48, 56. The generated key is always `documents/<positive-id>.pdf`, so the containment guard cannot be violated through the public API. Atomic-move fallback requires a filesystem provider that rejects atomic moves; the default provider supports them. Cleanup failure requires an injected filesystem error and is not deterministic on the normal filesystem.
- `TemplateValidationService.java`: 79, 108, 149–150, 161, 228. Tests cover blank/null HTML, parser configuration failure, missing placeholders, Mustache comments, and missing nested values. JaCoCo does not mark the always-throwing `fail(...)` calls or `continue`/`break` transfers as covered because control leaves the line before a coverage probe. The `Collectors.toMap` merge lambda on line 149 is unreachable because the list is deduplicated with `distinct()` first. The nonfatal SAX error callback and parser-configuration catch were exercised by deterministic test providers; line 99 and line 107 are now covered.

### Document history performance dataset

The MySQL 8 seed script is `scripts/performance/seed-documents-100k.sql`. It creates and uses only the dedicated `document_generation_perf` database. It adds four clearly named seed templates and version 1 records, then inserts up to 100,000 rows under dataset key `document-history-100k-v1`. It is repeatable and additive: a unique seed key/sequence and `INSERT IGNORE` skip rows already present. It does not update or delete existing records and creates no PDF files. READY rows carry representative file keys and size/page metadata only. Run it with the MySQL CLI after setting `DB_PASSWORD` in the current PowerShell process:

```powershell
$env:MYSQL_PWD = $env:DB_PASSWORD
Get-Content .\scripts\performance\seed-documents-100k.sql -Raw | mysql --host=127.0.0.1 --user=root
Remove-Item Env:MYSQL_PWD
```

The separate opt-in MySQL benchmark is `DocumentHistoryMySqlPerformanceTest`; it does not seed or mutate data. It first confirms that `SELECT DATABASE()` returns exactly `document_generation_perf`, that dataset key `document-history-100k-v1` contains exactly 100,000 rows with valid template/version relationships, and that the required history indexes exist. Hibernate schema management is explicitly disabled with `spring.jpa.hibernate.ddl-auto=none` and `spring.jpa.generate-ddl=false`. The JDBC URL is fixed to `jdbc:mysql://localhost:3306/document_generation_perf`; database credentials are supplied only through `DOCUMENT_PERF_DB_USERNAME` and `DOCUMENT_PERF_DB_PASSWORD` in the Maven process. Rabbit listeners and Rabbit admin startup are disabled for this benchmark.

Run the MySQL benchmark only after the dedicated database and dataset already exist. In PowerShell, supply credentials in the current process (the password is not placed in the command line or a tracked file), then run the single opt-in test:

```powershell
$env:DOCUMENT_PERF_DB_USERNAME = Read-Host 'Performance database username'
$securePassword = Read-Host 'Performance database password' -AsSecureString
$env:DOCUMENT_PERF_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $securePassword).Password
.\mvnw.cmd '-Ddocument.performance.mysql=true' '-Dtest=DocumentHistoryMySqlPerformanceTest' test
Remove-Item Env:DOCUMENT_PERF_DB_USERNAME, Env:DOCUMENT_PERF_DB_PASSWORD
```

It performs five warm-up and 30 measured GET requests for each scenario: unfiltered history at page size 100, and READY + template + inclusive date range at page size 100. It checks MySQL `EXPLAIN` selects `idx_documents_created_at` and `idx_documents_status_template_created_at`, and verifies the dataset count remains 100,000 after requests. Requests are made with MockMvc inside the application process, so these timings measure controller/service/repository/database work without external HTTP network latency.

Actual MySQL verification against MySQL 8.0.46 succeeded: the dedicated database and dataset checks passed; all seeded template/version relationships were valid; both expected indexes were selected by EXPLAIN; and the count remained 100,000. Each scenario completed 5 warm-ups and 30 measured requests. Unfiltered history (size 100) averaged **159.649 ms**, p95 **221.484 ms**. READY + template + date-filtered history (size 100) averaged **119.746 ms**, p95 **318.543 ms**. These are local in-process test measurements and are not network or production latency guarantees.

Run the isolated H2 seed/query/latency test with:

```powershell
.\mvnw.cmd -Ddocument.performance=true -Dtest=DocumentHistoryPerformanceTest test
```

This opt-in MockMvc benchmark batch-inserts **100,000** metadata rows into a fresh in-memory H2 database, verifies pagination and combined status/template/date filters, and measures five warm-up plus 30 timed requests per scenario. Actual H2 results on this machine were:

| Scenario | Average | p95 |
| --- | ---: | ---: |
| All-history page, size 100 | 60.839 ms | 107.348 ms |
| READY + template + date filter, page size 100 | 38.853 ms | 80.739 ms |

These are in-process H2 test measurements, not MySQL or network production latency. Indexes are declared in `Document` for `created_at`, `(status, created_at)`, `(template_id, created_at)`, and `(status, template_id, created_at)`. The additive MySQL migration is `src/main/resources/db/manual/002_document_history_performance_indexes.sql`; it checks `information_schema` and adds only missing indexes.

## Invoice and certificate template presets

When creating a template, choose **Professional invoice** or **Certificate of achievement** in the starting-preset selector. Each preset fills in editable XHTML, CSS, and sample JSON and uses the existing authenticated draft PDF preview. Presets are starting points; the resulting template follows normal CRUD, XHTML and placeholder validation, immutable version creation, and document snapshot workflows.

The invoice preset expects `company`, `invoiceNumber`, `invoiceDate`, `customer`, `items`, `taxRate`, and `payment` data. Each `items` entry has `name`, `description`, `quantity`, and `unitPrice`. The backend derives each `lineTotal = quantity × unitPrice`, sums those rounded line totals into `subtotal`, computes `taxAmount = subtotal × taxRate / 100`, and derives `grandTotal = subtotal + taxAmount`. Currency outputs use two decimal places. Calculated fields supplied by a caller are overwritten from the source item amounts. The same calculation and validation path runs during template sample validation, document creation, saved and draft preview, synchronous PDF generation, and snapshot-based asynchronous rendering. Calculated fields are derived for rendering and do not alter the original request JSON or immutable snapshot.

The certificate preset includes organization, recipient, achievement/course, description, issue date, certificate ID, and an authorized signer/signature area. Both presets use Mustache placeholders and repeating sections supported by the existing renderer and generate PDFs through the existing Flying Saucer/OpenPDF adapter.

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
- [x] Immutable template versions and per-document template snapshots; async worker renders saved snapshot content.
- [x] Template CRUD manually verified in Postman and MySQL (`document_generation.doc_templates`; final record count: 1).
- [x] Mustache-style rendering and synchronous Flying Saucer/OpenPDF PDF generation engine.
- [x] Editable professional invoice and certificate template presets with validated invoice calculations.
- [x] Day 5 complete Maven test suite: 22 passed, 0 failures, 0 errors; BUILD SUCCESS.
- [x] RabbitMQ configuration tests: 3 passed, verifying durable queue, direct exchange, and routing-key binding.
- [x] React frontend in `frontend/` (dashboard, template management and preview, generation, history with date filters, details, PDF download, JWT sign-in, and invoice/certificate presets); latest `npm test` passed 20 tests and `npm run build` succeeded.
- [x] Local Docker Compose configuration for RabbitMQ and SeaweedFS; Compose config validation succeeded.
- [x] Container runtime verification reported by the user: RabbitMQ Up and healthy; SeaweedFS Up and running; successful startup logs and image pulls.
- [x] RabbitMQ AMQP dependency, environment-based connection settings, and durable queue/exchange/binding configuration.
- [x] RabbitMQ producer service and Mockito tests for publishing and failure handling.
- [x] RabbitMQ consumer delegates document messages to the asynchronous PDF worker; bounded retries and durable dead-letter routing remain configured.
- [x] Asynchronous worker renders stored template/data, reads the actual PDF page count, stores output through `DocumentStorage`, and updates document status and metadata.
- [x] SeaweedFS is the default S3-compatible storage adapter; the local filesystem adapter remains available with the `local-storage` profile.
- [x] Document persistence foundation: `Document` entity, `DocumentStatus` lifecycle enum, and `DocumentRepository`. Request data is mapped as a MySQL 8 JSON column; repository persistence and nested JSON round-trip are covered with H2.
- [x] `POST /api/documents` validates requests and templates, persists a queued document, and publishes one RabbitMQ message; reported publish failures mark the persisted row `FAILED`.
- [x] `GET /api/documents` returns DTO-based history with pagination, status/template/date filters, inclusive date bounds, newest-first ordering, and invalid-query responses.
- [x] `GET /api/documents/{id}` returns document metadata as a DTO; `GET /api/documents/{id}/download` serves ready PDFs through `DocumentStorage`.
- [x] Document creation unit, validation, and H2-backed integration tests.
- [x] Latest full Maven suite: 74 tests, 0 failures, 0 errors, 1 optional integration test skipped; BUILD SUCCESS (temporary JDK 24 override; verify under configured JDK 27).
- [x] Asynchronous worker unit tests cover state transitions, rendering/storage failures, and duplicate deliveries.
- [x] SeaweedFS S3-compatible storage adapter with mocked upload/read/delete and bucket provisioning tests.
- [x] Actual SeaweedFS bucket access and PDF upload/read/delete verification via the opt-in integration test.
- [ ] Live RabbitMQ integration verification.
- [x] JWT login/token API and JWT protection for API routes, with `/api/auth/login` and `/actuator/health` public.
- [ ] Application container image and CI/CD.
- [ ] AWS deployment and verification.
- [x] GitHub repository initialized and project commits pushed.

Latest recorded Git commit: `706f1c7`.
