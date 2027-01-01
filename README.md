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
- **Implemented:** React screens and API integration cover dashboard metrics, template CRUD and draft preview, generation, document history, details, and PDF download. Frontend tests and the production build have passed in the recorded verification runs.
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
| Backend | Java 27, Spring Boot 4.2.1, Maven | Layered REST API and asynchronous worker implemented |
| Persistence | Spring Data JPA, MySQL 8 | Template/version/document schema and history indexes implemented; dedicated 100K performance dataset verified |
| Rendering | Mustache-style renderer, Flying Saucer 10.8.0 / OpenPDF | XHTML and placeholder validation runs before save and render |
| Messaging and storage | RabbitMQ, SeaweedFS S3 API, local filesystem profile | Async worker and SeaweedFS upload/read/delete verified locally |
| Security | Spring Security OAuth2 Resource Server, signed JWT | JWT login and validation implemented for `/api/**`; only `/api/auth/login` and `/actuator/health` are public |
| Frontend | React, TypeScript, Vite, Mantine, React Router, TanStack Query, Axios | 20 Vitest tests passed and production build passed in the latest recorded frontend run |
| Delivery | Docker Compose, Dockerfiles, GitHub Actions, Render API | Local full-stack Compose setup and a manual, gated Render deployment path are configured; this workflow revision has not yet been verified on GitHub Actions, and Render deployment has not started |

## Architecture overview

The architecture has a React client calling a Spring Boot REST API. Spring Security issues and validates stateless HS256 JWTs; the React client sends bearer tokens to all API calls. Template edits append an immutable `DocTemplateVersion` row and advance the template's current version number. Each new document stores its request JSON, version reference, and a JSON copy of the version's name, type, HTML, CSS, sample data, and capture time before the queue message is published. The asynchronous worker renders from that saved snapshot rather than mutable template content. Spring Data JPA persists this state in MySQL. The synchronous PDF endpoint uses a Mustache-style `TemplateRenderer`, then the separate Flying Saucer/OpenPDF `PdfRenderer`, and returns PDF bytes directly. The worker counts pages from PDF bytes with OpenPDF, stores the file through `DocumentStorage`, and marks the row `READY`. The default `seaweedfs` profile uses the S3-compatible gateway; an explicit `local-storage` profile uses the local filesystem adapter. Both implement upload, read, and delete through the same interface. RabbitMQ retries and dead-letter routing remain in place. A live SeaweedFS test verified upload, byte-identical download, delete, and post-delete 404 behavior.

**Implemented today:** the Spring Boot Maven project, template and document entities/repositories, immutable template versions and per-document snapshots, template CRUD API, synchronous PDF generation, draft and saved-template previews, document creation/history/details/download APIs, RabbitMQ topology/producer/consumer, asynchronous PDF worker, and stateless JWT authentication. The worker uses Mustache rendering, Flying Saucer/OpenPDF rendering and page counting, and `DocumentStorage`. The default SeaweedFS S3 adapter supports upload/read/delete and bucket provisioning; local filesystem storage is selectable with the `local-storage` profile. A live SeaweedFS test verified bucket access, generated-PDF upload, metadata, byte-identical download, deletion, and post-delete 404. Processing failures are recorded when the guarded status transition succeeds and are propagated into the configured bounded retry/dead-letter handling. The React/Vite frontend covers dashboard metrics, template CRUD/preview, generation, history, details, download, and JWT login. Its latest recorded frontend run had 20 passing tests and a successful production build.

### Template validation

The backend parses template HTML with a secure XML parser before template creation/update and before saved-template previews, document queueing, and worker rendering. Markup must be well-formed XHTML (including a single root element and closed tags); validation errors return HTTP 400 as the normal `ApiError` JSON shape, with line/column details when the parser reports them and no stack trace. The shared Mustache validation checks nested properties and values in each item of repeating sections against sample data at save time and against request data before queueing/rendering. A missing section value is reported as missing; an empty array is valid and has no item fields to inspect. Declare an intentionally optional value in an ignored Mustache comment, for example `{{! optional: customer.nickname }}`. Optional declarations are global to that template. The renderer’s existing nested lookup and repeating-section behavior is retained.

The template editor provides separate HTML and CSS text editors in a responsive two-column desktop layout and one column on narrow screens. Sample JSON is parsed on every edit, can be formatted with the **Format JSON** action, and blocks template save while malformed or not an object. The live PDF preview waits 600 ms after edits, then posts the unsaved XHTML/CSS/data to `POST /api/templates/preview/pdf` through the shared JWT-authenticated Axios client. Its request body has `html`, `css`, and `data` only; it needs no template ID. The backend constrains the saved-preview route to numeric IDs (`POST /api/templates/{id}/pdf`) so the literal `preview` segment cannot be converted to an ID. Draft preview uses the shared XHTML and placeholder validator and returns an inline PDF; it performs no template persistence or version creation. The saved-template preview action remains available from the template list.

## Folder structure

```text
src/main/java/com/growfin/document_generation/
  config/       # security, RabbitMQ, and SeaweedFS configuration
  controller/   # authenticated REST endpoints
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
docs/design.md  # current as-built system design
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

The document creation endpoint requires a positive `templateId` and a non-empty JSON object in `data`. It returns `404 Not Found` when the template does not exist. On a reported RabbitMQ publish failure, the persisted row is changed to `FAILED` with an error and finish time, and the API returns `503 Service Unavailable`. The worker reads the database document ID from message metadata, atomically claims only `QUEUED` or retryable `FAILED` rows, and skips duplicate deliveries for rows already `RENDERING` or `READY`. It marks processing failures `FAILED` when the guarded status update succeeds and rethrows them so RabbitMQ's bounded retry/dead-letter path applies. Generated files use a deterministic `documents/{id}.pdf` key, so retries replace the same file key rather than creating a second key. The default storage adapter is SeaweedFS S3-compatible storage; `local-storage` remains available as an explicit profile. Page count is read from generated PDF bytes with OpenPDF. The synchronous PDF endpoint remains available. Every API route other than `POST /api/auth/login` requires a valid JWT. Database transactions cover claim and status updates, not rendering or storage. MySQL and RabbitMQ do not share an atomic transaction; there is no transactional outbox or broker-confirmed exactly-once delivery. The as-built architecture and production considerations are in [docs/design.md](docs/design.md).

`PUT /api/templates/{id}` appends the next immutable version and updates `current_version_number`; it does not update older version rows. `POST /api/documents` resolves the current version and stores its id and full snapshot in the document row before publishing. The worker reads the saved HTML/CSS from that snapshot, so a later template edit cannot change an already-queued document's rendering. Retrieve a document's captured content at `GET /api/documents/{id}/template-version`.

The H2 integration test creates a document from the initial **Professional Invoice** version, edits that template to create the next version, and verifies the document still reports the original version and content through `GET /api/documents/{id}/template-version`. Live verification of a particular stored document depends on the API and MySQL being reachable; when they are not running, this integration test verifies the behavior but cannot identify the live row's contents.

Document details are returned as a DTO containing the document and template IDs, status, timestamps, PDF byte size and page count. `lastError` is omitted unless a failure populated it. The download route serves bytes only for `READY` documents; other statuses return `409 Conflict` without accessing storage. A missing document or missing stored object returns `404 Not Found`; a storage outage returns `503 Service Unavailable`. If a stored PDF object goes missing after the row became `READY`, the download reports the missing object but does not change the document status.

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

## Local Docker deployment

Prerequisites: Docker Desktop with Docker Compose v2. The Compose stack builds and runs the React frontend and Spring Boot backend along with MySQL 8, RabbitMQ, and SeaweedFS.

1. Copy `.env.example` to `.env` and replace all local-only example credentials. Never commit `.env` or use the placeholder values in production.
   - Windows PowerShell: `Copy-Item .env.example .env`
   - macOS/Linux: `cp .env.example .env`
   If `.env` already exists, preserve its values and add the new MySQL, application login, JWT, and frontend port variables from `.env.example`; do not replace it blindly.
2. Validate the resolved Compose configuration without starting containers:

   ```sh
   docker compose --env-file .env config --quiet
   ```

3. Build and start the full stack:

   ```sh
   docker compose --env-file .env up --build -d
   docker compose --env-file .env ps
   ```

   Compose waits for MySQL, RabbitMQ, and SeaweedFS health checks before starting the backend, then waits for the backend health endpoint before starting the frontend.

4. Open the services:
   - Document Studio frontend: `http://localhost:3003` by default (host port is configurable with `FRONTEND_HOST_PORT`)
   - Spring Boot API: `http://localhost:8081` (host port is configurable with `BACKEND_HOST_PORT`)
   - RabbitMQ management: `http://localhost:15672`
   - SeaweedFS S3-compatible API: `http://localhost:8333`
   - MySQL: `localhost:3307` (host port is configurable with `MYSQL_HOST_PORT`)

   The frontend uses the same-origin `/api` path. Nginx forwards it to the backend service on the Compose network, so no browser CORS setting or hardcoded host address is needed. The backend reaches MySQL, RabbitMQ, and SeaweedFS through the service names `mysql`, `rabbitmq`, and `seaweedfs`.

5. View startup logs with `docker compose --env-file .env logs -f backend frontend`. Stop the stack with `docker compose --env-file .env down`; this keeps the named data volumes. Do not add `--volumes` unless you intentionally want to remove persisted database, queue, and object-storage data.

The Compose stack preserves the RabbitMQ management ports and health check, the SeaweedFS mini-mode data volume, and the dedicated `document-generation-network`. MySQL data persists in `mysql_data`. Host ports are bound to localhost only. The Compose host ports are frontend `3003` by default (configurable with `FRONTEND_HOST_PORT`), backend `8081`, and MySQL `3307`; their internal container ports remain `80`, `8080`, and `3306`. Inside the Compose network, the backend still connects to MySQL on `mysql:3306`. Compose uses `DB_PASSWORD` for the MySQL application user and Spring datasource, so no separate `MYSQL_PASSWORD` variable is needed. `MYSQL_ROOT_PASSWORD` falls back to `DB_PASSWORD` if it is absent. The unchanged direct Windows application configuration still uses username `root` and `DB_PASSWORD`; the sample sets both MySQL passwords equal for that setup. Missing `MYSQL_DATABASE`, `MYSQL_USER`, `SEAWEEDFS_REGION`, and `SEAWEEDFS_BUCKET` values also have non-secret Compose defaults.

For direct Windows development outside Compose, keep using `localhost` service addresses: MySQL username `root` with `DB_PASSWORD`, RabbitMQ defaults to `localhost:5672`, and SeaweedFS uses `SEAWEEDFS_ENDPOINT=http://localhost:8333`. Compose’s `.env` values are passed into containers but are not automatically exported to a separate PowerShell process.

The application reads RabbitMQ connection settings from `RABBITMQ_HOST` (defaults to `localhost`), `RABBITMQ_PORT` (defaults to `5672`), `RABBITMQ_DEFAULT_USER`, and `RABBITMQ_DEFAULT_PASS`. Make these variables available to Spring Boot; Compose’s `.env` file is not automatically exported to a separate PowerShell process. The durable exchange, queue, and routing key are `document-generation.exchange`, `document-generation.queue`, and `document-generation.generate`. Messages carry a UUID job ID, template ID, request timestamp, and small metadata map; the database document ID is `metadata.documentId`, and PDF bytes are not sent through RabbitMQ. The consumer delegates to the worker. Conditional updates transition `QUEUED` → `RENDERING` → `READY` or `FAILED`; RabbitMQ retries can transition `FAILED` back to `RENDERING`. Deliveries for `RENDERING` or `READY` are skipped, and failures propagate through the configured retry and dead-letter handling. The `seaweedfs` Spring profile is the default and uses the AWS SDK for Java 2.x S3 client with endpoint override, path-style requests, environment credentials, a configured region, and bucket name. The `local-storage` profile selects `LocalFileDocumentStorage` explicitly. No silent fallback occurs. The adapter supports PDF upload, read, and delete with stable keys. The synchronous PDF endpoint is unchanged and remains covered by service and renderer tests.

The SeaweedFS gateway endpoint is `http://localhost:8333` for this Compose setup. SeaweedFS documents environment-provided AWS credentials for mini mode; the AWS SDK endpoint override is configured with path-style access for S3-compatible gateways. See the [SeaweedFS mini quick start](https://github.com/seaweedfs/seaweedfs/wiki/Quick-Start-with-weed-mini) and [AWS SDK endpoint configuration](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/endpoint-config.html).

The optional live storage test is disabled during the normal suite. To run it against a started local SeaweedFS instance, set `SEAWEEDFS_INTEGRATION_TEST=true` and all required `SEAWEEDFS_*` variables in the Maven process environment, then run `.\mvnw.cmd -Dtest=SeaweedFsStorageIntegrationTest test`. It generates a real PDF, checks bucket access, uploads the file, verifies content type and byte length, downloads and compares the bytes, then deletes the object and verifies a 404 on a subsequent read. This live check passed against the local service at `http://localhost:8333`.

## Environment variables

Use `.env.example` as the variable-name and local-placeholder reference. Copy it to `.env` for Docker Compose, then replace the example credentials with private local values. Do not commit `.env`; the example values are placeholders, not production credentials. Compose reads `.env` only when passed with `--env-file`, as in the commands below. A separate PowerShell process running Spring Boot does not automatically inherit these values.

The Compose variables are:

- **MySQL:** `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, and `MYSQL_HOST_PORT`. `DB_PASSWORD` is the application user's password and is also used by Spring. The example keeps it equal to the root password for the direct Windows configuration, which connects as `root`.
- **RabbitMQ:** `RABBITMQ_DEFAULT_USER` and `RABBITMQ_DEFAULT_PASS`.
- **SeaweedFS:** `SEAWEEDFS_ACCESS_KEY_ID`, `SEAWEEDFS_SECRET_ACCESS_KEY`, `SEAWEEDFS_ENDPOINT`, `SEAWEEDFS_REGION`, and `SEAWEEDFS_BUCKET`.
- **Application login/JWT:** `APP_AUTH_USERNAME`, `APP_AUTH_PASSWORD`, `APP_JWT_SECRET_BASE64`, and optional `APP_JWT_ACCESS_TOKEN_TTL` (defaults to `PT15M`). The Base64 signing secret must decode to at least 32 random bytes.
- **Host ports:** `BACKEND_HOST_PORT` and `FRONTEND_HOST_PORT` (defaults `8081` and `3003`). MySQL defaults to host port `3307`.

### Spring Boot application

For direct Windows development, create/use MySQL database `document_generation`, start RabbitMQ and SeaweedFS locally, and provide `DB_PASSWORD`, RabbitMQ credentials, application login credentials, and a valid JWT signing secret to the current process. With the default `seaweedfs` profile, also provide SeaweedFS credentials and endpoint variables. Spring Boot properties use MySQL `localhost:3306`; the Docker-published MySQL port is `localhost:3307`. The `.env` file is not automatically loaded by `spring-boot:run`.

From the project root, compile with `./mvnw.cmd compile` on Windows or `./mvnw compile` on Unix-like systems. Start the backend with `./mvnw.cmd spring-boot:run` or `./mvnw spring-boot:run`. The direct application listens on port `8080` by default. Alternatively, the Docker Compose instructions above start the whole application with its dependencies.

### React frontend

The Vite application is under `frontend/`. Mantine core, hooks, and notifications use the compatible `8.3.18` line, with Tabler icons `3.64.0`. Copy `frontend/.env.example` to `frontend/.env` when the backend is not at `http://localhost:8080`, then set `VITE_BACKEND_URL` to the backend origin. The Vite development server proxies `/api` to this origin, so local development does not require a CORS change. Start the UI with `cd frontend`, `npm ci`, and `npm run dev`. Run `npm test` for the Vitest checks and `npm run build` for TypeScript checking and the production build. The shared Vitest setup provides browser API mocks for jsdom. The latest recorded frontend run passed all **20 tests** and `npm run build`.

The backend exposes `POST /api/auth/login` with JSON `{ "username": "…", "password": "…" }`. A successful response is `{ "accessToken": "<signed JWT>", "tokenType": "Bearer", "expiresInSeconds": 900 }` (the duration is configurable). The token uses HS256, with `iss=document-generation`, the configured username as `sub`, `iat`, `exp`, and `scope=documents`. Send it as `Authorization: Bearer <accessToken>` for API requests. `/api/auth/login` and `/actuator/health` are public; all other routes, including template APIs, require a valid token. Missing, invalid, and expired tokens return JSON `401`; authorization failures return JSON `403`.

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

The configured account is a single application-level credential held by an in-memory Spring Security user service; this milestone does not add user registration, a user database, refresh tokens, or role-based application endpoints. The frontend keeps the access token in memory only (not browser storage), clears it on expiry or `401`, and opens sign-in again. A page refresh requires signing in again. `.env.example` contains local placeholders that must be replaced; it does not contain real credentials.

## Verify health and generate a document

With the Docker Compose stack running, check the public health endpoint:

```powershell
Invoke-RestMethod http://localhost:8081/actuator/health
```

The response should report `UP`. For a direct backend run, use `http://localhost:8080/actuator/health` instead.

The frontend opens a sign-in dialog and sends credentials to `POST /api/auth/login`. The configured environment account is not stored in this README. A successful login returns a signed JWT; the frontend keeps it in memory and sends `Authorization: Bearer <accessToken>` on protected requests. The token is cleared when it expires or a protected request returns `401`; signing in again is required after a page refresh. Only login and `/actuator/health` are public.

Main workflow:

1. Sign in using the configured `APP_AUTH_USERNAME` and `APP_AUTH_PASSWORD`.
2. Create a template from the professional invoice/certificate preset or enter HTML, CSS, and sample JSON. The editor validates JSON and provides an unsaved draft PDF preview.
3. Open **Generate document**, select a template, enter a non-empty JSON object, and queue the request. `POST /api/documents` returns `202 Accepted` with the document ID and `QUEUED` status.
4. Follow progress in the dashboard, history, or `GET /api/documents/{id}`. The worker transitions the job through `RENDERING` to `READY` or `FAILED`.
5. Download the PDF from the document details page when its status is `READY`.

For the local development server outside Compose, with MySQL, RabbitMQ, SeaweedFS (unless using the explicit `local-storage` profile), and all required environment variables available in the current shell, run `./mvnw.cmd spring-boot:run` on Windows or `./mvnw spring-boot:run` on Unix-like systems. The direct backend uses port `8080` by default. In another shell, start the frontend with the commands in the React frontend section. The `.env` file is not automatically imported by either shell process.

## Testing

Use Java 27 for backend commands. On Windows:

```powershell
.\mvnw.cmd clean verify
```

On macOS/Linux:

```sh
./mvnw clean verify
```

To verify frontend tests and the production bundle:

```sh
cd frontend
npm ci
npm test
npm run build
```

### Browser end-to-end tests (Playwright)

The Chromium Playwright suite exercises the real login, template, document generation, history filter, filter reset, and pagination flows. It uses a separate `docker-compose.e2e.yml` stack with its own Compose network and named MySQL/SeaweedFS volumes. Its fixed `e2e-*` credentials are test-only placeholders; it does not use credentials from `.env`, production credentials, or change the normal `docker-compose.yml` stack. The E2E stack publishes only its frontend at `http://localhost:3004` by default.

On Windows PowerShell, from the project root:

```powershell
docker compose --env-file .env.example -p document-generation-e2e -f docker-compose.e2e.yml up --build --detach --wait
cd frontend
npm ci
npx playwright install chromium
npm run test:e2e:typecheck
npm run test:e2e
```

The suite has `retries: 0` and one worker. It uses Playwright's locator and assertion polling for worker completion and has no fixed sleeps. To meet the capstone repeatability check locally, run `npm run test:e2e` three times in sequence. To stop only this E2E stack while retaining its named data volumes, return to the project root and run `docker compose -p document-generation-e2e -f docker-compose.e2e.yml down --remove-orphans` (do not add `--volumes` if the data should be retained). `PLAYWRIGHT_BASE_URL` can override the default test URL.

GitHub Actions builds this isolated E2E Compose stack on the runner, installs Chromium, type-checks the E2E TypeScript, and runs the suite three times sequentially with retries disabled. Any failed run fails the workflow. Playwright HTML reports and per-run test results are uploaded as the `playwright-e2e-reports` artifact. The current project baseline has reported three consecutive successful hosted E2E runs; the expanded workflow revision described below still needs its own hosted run.

Latest final verification on Java 27.0.1.1: `./mvnw.cmd clean verify` completed with **BUILD SUCCESS** (176 tests, 0 failures, 0 errors, 3 skipped). The first attempt hit a JVM native-memory allocation failure during test compilation; bounding Maven heap and compiler concurrency resolved it without code changes. Frontend `npm test` initially hit Vitest worker `ERR_IPC_CHANNEL_CLOSED`; `npm test -- --maxWorkers=1` passed **20 tests across 7 files**. `npm run build` succeeded; Vite emitted a non-blocking large JavaScript chunk advisory. Normal tests do not require a running RabbitMQ or SeaweedFS service; live storage and performance tests are opt-in.

### Code coverage

JaCoCo 0.8.16 runs with Maven tests and creates HTML and XML reports during `verify`. Open `target/site/jacoco/index.html` for the navigable report; the XML report is at `target/site/jacoco/jacoco.xml`. Latest generated JaCoCo report: **99.12% line coverage (1,122/1,132)** and **88.65% branch coverage (406/458)**. This does not confirm 100% line coverage. No coverage threshold is enforced.

### Mutation testing

PIT 1.31.1 is configured for the service package only, with JUnit 5 test discovery through `pitest-junit5-plugin` 1.2.3. Configuration, DTO, entity, and other non-service packages are outside the mutation target. Run `./mvnw.cmd -Dpit=true org.pitest:pitest-maven:mutationCoverage` on Windows or `./mvnw -Dpit=true org.pitest:pitest-maven:mutationCoverage` on Unix-like systems. The HTML report is written to `target/pit-reports/index.html`. Latest Java 27 run completed with **BUILD SUCCESS**, killing **267 of 322 mutations (83%)**. No threshold is enforced.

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

## Docker and GitHub Actions CI/CD

The root `Dockerfile` builds the Spring Boot application with Java 27 and runs it as a non-root user. `frontend/Dockerfile` builds with Node.js 22 and serves the Vite bundle through Nginx. Normal Compose includes MySQL, RabbitMQ, SeaweedFS, backend, and frontend; the default frontend URL is `http://localhost:3003`, backend `http://localhost:8081`, MySQL `localhost:3307`, RabbitMQ `localhost:5672` (management `http://localhost:15672`), and SeaweedFS `http://localhost:8333`. To start the local stack, copy `.env.example` to `.env`, replace placeholders privately, then run `docker compose --env-file .env up --build -d`. Verify with `docker compose --env-file .env ps` and `http://localhost:8081/actuator/health`. Stop with `docker compose --env-file .env down`; omit `--volumes` to retain data.

GitHub Actions is the only CI/CD platform. `ci.yml` is the event orchestrator for feature/main pushes, pull requests targeting `main`, and manual workflow dispatch. Reusable workflows keep the backend, isolated browser tests, version check, and SonarCloud analysis in separate files without defining competing push/PR triggers. A feature push with an open same-repository PR to `main` skips duplicate heavy CI; the PR event runs the full checks. Concurrency is separated by event type and branch so push and PR runs cannot cancel one another. Separate workflows validate conventional commit messages and PR titles.

### Workflow responsibilities

- `backend-ci.yml`: Temurin Java 27, executable Maven Wrapper, `./mvnw --batch-mode --no-transfer-progress clean verify` (compile, backend tests and JaCoCo verification), then PIT mutation testing. It publishes Surefire, JaCoCo and PIT reports and supplies compiled classes plus JaCoCo XML to SonarCloud.
- `ci.yml` frontend job: Node.js 22, `npm ci`, `npm test -- --maxWorkers=1`, `npm run build` (including strict TypeScript compilation), and normal Docker Compose validation.
- `e2e-ci.yml`: validates and builds the isolated `docker-compose.e2e.yml` stack, installs Chromium dependencies, type-checks Playwright, and runs three complete sequential suites with `retries: 0`. It uploads reports/traces and scoped Compose diagnostics on failure. It only operates on project `document-generation-e2e`; cleanup runs `down --remove-orphans` without `--volumes`, so it does not remove named volumes or unrelated containers.
- `project-version-check.yml`: checks Spring Boot 4.2.1, Java 27, Node.js 22, Docker runtime declarations, and documentation. Maven project version `0.0.1-SNAPSHOT` and frontend package version `1.0.0` are intentionally separate version tracks and are validated independently.
- `commit-message-check.yml` and `pr-title-check.yml`: enforce Conventional Commit-style commit subjects and PR titles. Standard merge commits and synthetic merge-group commits are handled safely.
- `ci.yml` security job: Trivy fails on HIGH/CRITICAL dependency vulnerabilities; Gitleaks scans repository history. No application secrets are needed for these checks.
- `sonarcloud-analysis.yml`: uses the Maven SonarScanner with compiled backend classes and `target/site/jacoco/jacoco.xml`, and analyzes backend Java plus frontend TypeScript sources. The repo currently has no frontend LCOV report, so frontend coverage is not imported. The scanner waits for SonarCloud’s quality gate and fails if it is not green. A project must first be created/imported in SonarCloud and configured; no hosted analysis has yet verified this integration. SonarSource recommends its Maven/Gradle scanner for those build systems, and SonarQube Cloud can fail CI on a failed quality gate ([Maven scanner guidance](https://github.com/SonarSource/sonarqube-scan-action), [SonarCloud GitHub integration](https://docs.sonarsource.com/sonarqube-cloud/discovering-sonarcloud/integration-with-devops-platforms/github)).

If GitHub branch protection is configured, the required check names from the caller workflow are **Frontend tests and build**, **Backend compilation, tests, JaCoCo, and PIT**, **Isolated Playwright end-to-end suite**, **Project version consistency**, **Dependency and secret scanning**, and **SonarCloud analysis and quality gate**. Commit/title checks appear as their own workflow checks. These names are documented for administrators; this change does not inspect or alter remote branch-protection settings.

### SonarCloud setup

Create/import this repository in SonarCloud and configure a project key and organization. Add the following GitHub settings by name; do not place values in the repository:

| Setting | Name | Purpose |
| --- | --- | --- |
| Actions secret | `SONAR_TOKEN` | Token for the SonarCloud project |
| Actions variable | `SONAR_ORGANIZATION` | SonarCloud organization key |
| Actions variable | `SONAR_PROJECT_KEY` | Imported SonarCloud project key |

If these settings are absent, the Sonar workflow fails with a clear setup error instead of reporting a successful scan. No SonarCloud analysis or quality gate is claimed as operational until a hosted run completes and the gate passes.

### Manual Render deployment

Render deployment remains manual-only. On `main`, choose **Actions → CI → Run workflow** and explicitly set `deploy_render` to true. Deployment is gated on frontend, backend, E2E, version, security, and SonarCloud jobs passing. For each service the workflow requests a deployment for the exact workflow SHA, polls that deployment’s Render API status and commit id until it is live, then checks the service URL. An existing HTTP 200 alone is not treated as evidence that the requested deployment completed. No deployment was performed as part of this change.

Configure these values in GitHub’s `render-production` environment:

| Setting | Name | Purpose |
| --- | --- | --- |
| Environment secret | `RENDER_API_KEY` | Trigger and read deploys for the existing Render services |
| Environment variable | `RENDER_BACKEND_SERVICE_ID` | Existing backend service ID |
| Environment variable | `RENDER_FRONTEND_SERVICE_ID` | Existing frontend service ID |
| Environment variable | `RENDER_BACKEND_HEALTH_URL` | Backend `/actuator/health` URL |
| Environment variable | `RENDER_FRONTEND_URL` | Frontend URL checked after the requested deploy is live |

Rollback by redeploying the previous known-good deployment for each service in the Render dashboard, then verify both URLs. Do not delete/recreate database or storage services as part of rollback. Jenkins is not used or planned. The repository’s current personal-account Gitleaks setup needs no license secret; if moved to an organization, configure the free `GITLEAKS_LICENSE` secret as required by Gitleaks.

### Running checks locally

```powershell
# Backend tests and JaCoCo
.\mvnw.cmd clean verify

# PIT mutation testing
.\mvnw.cmd -Dpit=true org.pitest:pitest-maven:mutationCoverage

# Frontend tests and production build
Set-Location frontend
npm ci
npm test -- --maxWorkers=1
npm run build
npm run test:e2e:typecheck

# Start the separate E2E stack, then run Playwright three times sequentially
Set-Location ..
docker compose -p document-generation-e2e -f docker-compose.e2e.yml up --build --detach --wait
Set-Location frontend
try {
  1..3 | ForEach-Object { npm run test:e2e; if ($LASTEXITCODE -ne 0) { throw "Playwright run failed" } }
} finally {
  Set-Location ..
  docker compose --env-file .env.example -p document-generation-e2e -f docker-compose.e2e.yml down --remove-orphans
}
```

The workflow’s three-run E2E loop is authoritative for CI because it stores separate reports for each run. Locally validate Compose files with `docker compose --env-file .env.example -f docker-compose.yml config --quiet` and `docker compose --env-file .env.example -f docker-compose.e2e.yml config --quiet`. The E2E commands explicitly use `.env.example` and do not depend on or import the local `.env` file.

## Known limitations and pending work

- The configured login is one application-level account; persisted users, document ownership, multi-tenant access control, and refresh tokens are not implemented.
- The database row is committed before RabbitMQ publishing. A process interruption between those operations can leave a `QUEUED` row without a message; a transactional outbox or reconciliation process is pending.
- Retry and dead-letter routing are configured, but an operator-facing dead-letter inspection/replay workflow is not implemented. Live RabbitMQ broker integration is not part of the normal automated suite.
- When a PDF object is missing from storage, the API returns `404`, but the document can remain `READY`; automatic repair/reconciliation is not implemented.
- Schema scripts under `src/main/resources/db/manual/` are manual, and Hibernate currently uses `ddl-auto=update`. A managed production migration process remains pending.
- Frontend unit/component tests use Vitest; browser E2E tests use Playwright and require Docker to start the isolated stack. The expanded workflow revision has not yet completed a hosted verification run.
- Render deployment is configured as a manual workflow-dispatch path for `main`; it has not started and is not complete. The Render services, database, message broker, storage, credentials, and environment settings were not modified.

## Deployment plan

**Planned platform: Render.** The workflow can request deployment to the existing services only through a manual `workflow_dispatch` on `main` after all required CI jobs pass. Deployment has not started and is not complete. Before use, configure the named GitHub Environment secret and variables above and confirm the existing services’ external dependency settings. The workflow waits for each exact requested commit to report `live` through the Render API, then checks the backend health endpoint or frontend URL. To roll back, use the Render dashboard to redeploy the previous known-good deploy for each service, then verify the backend health endpoint and frontend URL. Do not delete or recreate the database or storage services during rollback. No AWS deployment is planned.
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
- [x] React frontend in `frontend/` (dashboard, template management and preview, generation, history with date filters, details, PDF download, JWT sign-in, and invoice/certificate presets); latest `npm test -- --maxWorkers=1` passed 20 tests across 7 files, and `npm run build` succeeded with a non-blocking large-chunk advisory.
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
- [x] Latest full backend `clean verify`: 175 tests, 0 failures, 0 errors, 3 skipped; BUILD SUCCESS on Java 27.0.1.1.
- [x] Targeted worker and repository tests after the claim-failure fix: 22 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS.
- [x] Asynchronous worker unit tests cover state transitions, rendering/storage failures, and duplicate deliveries.
- [x] SeaweedFS S3-compatible storage adapter with mocked upload/read/delete and bucket provisioning tests.
- [x] Actual SeaweedFS bucket access and PDF upload/read/delete verification via the opt-in integration test.
- [ ] Live RabbitMQ integration verification.
- [x] JWT login/token API and JWT protection for API routes, with `/api/auth/login` and `/actuator/health` public.
- [x] Backend and frontend Dockerfiles plus full-stack Docker Compose services and health checks.
- [x] GitHub Actions pipeline configuration for feature/main pushes and PRs: frontend/backend quality gates, JaCoCo/PIT, three sequential isolated Playwright runs, Compose/image validation, Trivy/Gitleaks scans, and report artifacts; the expanded workflow revision still needs a hosted run.
- [ ] Render deployment and verification (not started).
- [x] GitHub repository initialized and project commits pushed.

Latest recorded Git commit: `706f1c7`.
