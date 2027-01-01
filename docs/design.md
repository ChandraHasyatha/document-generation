# System Design — Document Generation (PDF)

This document describes the implementation present in the repository. It replaces the original early-stage design snapshot. It does not describe an AWS deployment or unimplemented production capabilities as complete.

## 1. System architecture

The application has a React single-page frontend and a Spring Boot REST backend. The backend process hosts the HTTP API and the RabbitMQ listener/worker. MySQL stores templates, immutable template versions, document requests, snapshots, statuses, and PDF metadata. PDF bytes are stored through a `DocumentStorage` adapter, with SeaweedFS S3-compatible storage selected by the default `seaweedfs` profile and local filesystem storage available through `local-storage`.

```mermaid
flowchart LR
    Browser[Browser]
    Frontend[React + TypeScript SPA\nVite build, Mantine UI]
    Nginx[Nginx\nSPA fallback and /api proxy]
    API[Spring Boot API\nControllers, DTOs, services]
    DB[(MySQL 8\nTemplates, versions, documents)]
    MQ[(RabbitMQ\nDurable generation queue)]
    Worker[Spring AMQP listener\nDocumentGenerationWorker]
    Render[MustacheTemplateRenderer\nFlyingSaucerPdfRenderer]
    Storage[DocumentStorage]
    Seaweed[(SeaweedFS S3 API)]
    Local[(Local filesystem\nexplicit profile)]

    Browser --> Frontend
    Frontend --> Nginx
    Nginx -->|/api/*| API
    API --> DB
    API -->|publish job| MQ
    MQ --> Worker
    Worker --> DB
    Worker --> Render
    Render --> Worker
    Worker --> Storage
    Storage --> Seaweed
    Storage -. selected only with local-storage profile .-> Local
    API -->|details, history, authorized download| DB
    API -->|PDF bytes via DocumentStorage| Storage
```

The queue listener is part of the backend application, rather than a separately deployed worker service. The synchronous saved-template PDF endpoint also remains available.

## 2. Backend layers and API surface

The backend uses constructor injection and separates HTTP, request/response models, use cases, persistence, and integration adapters.

- **Controllers** translate HTTP requests and responses. `TemplateController` exposes template CRUD, saved-template PDF generation, and draft PDF preview. `DocumentController` exposes document creation, history, details, template-version snapshot retrieval, and PDF download. `AuthController` exposes login.
- **DTOs** define API contracts and validation. Controllers do not return JPA entities. Template and document requests validate required fields and JSON-object data. `GlobalExceptionHandler` maps validation and application failures into structured API errors.
- **Services** implement use cases. `TemplateServiceImpl` validates and manages templates; `TemplateVersionService` creates and reads versions; `DocumentCreationServiceImpl` snapshots and queues requests; `DocumentHistoryServiceImpl` validates and queries filters; `DocumentReadServiceImpl` serves details, historical snapshots, and stored PDF content; `DocumentGenerationServiceImpl` coordinates synchronous and draft rendering; `DocumentGenerationWorker` coordinates asynchronous rendering and state updates.
- **Repositories** use Spring Data JPA. `DocTemplateRepository`, `DocTemplateVersionRepository`, and `DocumentRepository` isolate database access. `DocumentRepository` includes history and conditional status-transition queries.
- **Integration interfaces** include `TemplateRenderer`, `PdfRenderer`, `PdfPageCounter`, and `DocumentStorage`. Their concrete implementations are separate from controllers and application services.

Important routes include:

| Method and path | Behavior |
| --- | --- |
| `POST /api/auth/login` | Validate configured application credentials and return a short-lived Bearer token. |
| `POST /api/templates` | Validate and create a template, including its first immutable version. |
| `GET /api/templates`, `GET /api/templates/{id}` | Read template DTOs. |
| `PUT /api/templates/{id}`, `DELETE /api/templates/{id}` | Update a template and append a version, or delete it. |
| `POST /api/templates/{id}/pdf` | Synchronously render a saved template as PDF. |
| `POST /api/templates/preview/pdf` | Render an unsaved draft without creating a template version. |
| `POST /api/documents` | Persist a document request and snapshot, then publish an asynchronous job; returns `202 Accepted`. |
| `GET /api/documents` | Paginated history with status, template, and inclusive date filters. |
| `GET /api/documents/{id}` | Read document metadata and status. |
| `GET /api/documents/{id}/template-version` | Read the historical template snapshot captured for the document. |
| `GET /api/documents/{id}/download` | Stream the PDF when the document is `READY`. |

## 3. React frontend

The `frontend/` application uses React and TypeScript, Vite, Mantine UI, React Router, TanStack Query, and Axios. `frontend/src/app/` configures the app and router; `components/` contains shared layout and state/status UI; `pages/` implements dashboard, templates, generation, history, document details, and not-found views; `features/` contains API and preset modules; `lib/` contains the Axios client, JSON helpers, error handling, and download helpers.

The template editor provides invoice and certificate presets, editable HTML and CSS, formatted sample JSON with immediate validation, and a debounced draft PDF preview. The document history page uses backend pagination and filters; the dashboard requests document counts and recent activity from the API. PDF downloads are initiated from document details. Nginx serves the SPA and forwards same-origin `/api/` requests to the backend.

The access token is kept in JavaScript memory for the current tab, sent as `Authorization: Bearer ...`, and cleared on expiry or an unauthorized response. It is not persisted in browser storage. Frontend automated tests use Vitest. No browser end-to-end suite is present in the repository.

## 4. Template validation and immutable versioning

`TemplateServiceImpl` calls `TemplateValidationService` before create and update. The shared validation path checks that HTML is well-formed XHTML, validates sample/request JSON objects, checks Mustache-style placeholders (including nested values and repeating sections), and supports an explicit optional-placeholder comment syntax. The same validation is used for saved and draft previews and document generation before PDF rendering. Validation failures are converted to readable structured client errors without returning stack traces.

Creating a template writes the current `doc_templates` row and version 1. Updating a template changes the current row and appends a new `doc_template_versions` row; it does not overwrite earlier version content. `DocTemplateVersion` is marked Hibernate `@Immutable`, its content fields are non-updatable, and `(template_id, version_number)` is unique. `DocTemplate.currentVersionNumber` identifies the current version.

Document creation captures the selected version ID and a JSON snapshot containing the template identity, version number, name, type, HTML, CSS, sample data, and capture time. The original request JSON is stored separately. The worker uses the snapshot for rendering, so later template edits do not change already queued document content. Existing records are handled by the manual template-version migration, which backfills version 1 and snapshots for existing documents.

The repository also contains editable invoice and certificate presets. Invoice line totals and invoice totals are prepared by `InvoiceDataCalculator`; the template displays the calculated data rather than hardcoding totals. The certificate preset provides organization, recipient, achievement, issue date, certificate ID, and signer fields.

## 5. PDF rendering

`MustacheTemplateRenderer` is the application’s Mustache-style HTML renderer. It supports values, nested properties, and repeating sections. It is not Thymeleaf. The renderer composes the validated template HTML and CSS; `FlyingSaucerPdfRenderer` converts the resulting XHTML to PDF using Flying Saucer and OpenPDF. `OpenPdfPageCounter` reads page count from generated PDF bytes.

Both synchronous PDF generation and the asynchronous worker reuse these abstractions. The draft-preview endpoint accepts current unsaved `html`, `css`, and `data`, validates and renders them without saving a template or creating a version.

## 6. RabbitMQ asynchronous generation and failure handling

`DocumentGenerationProducer` publishes a small JSON `DocumentGenerationMessage` through `RabbitTemplate` to the durable direct exchange `document-generation.exchange` with routing key `document-generation.generate`. The message contains a job UUID, template ID, request time, and metadata; the numeric database document ID is carried in `metadata.documentId`. PDF bytes are not placed on the queue.

`DocumentGenerationConsumer` listens to `document-generation.queue` with the Jackson JSON message converter and delegates to `DocumentGenerationWorker`. The worker uses a conditional database update to claim `QUEUED` or retryable `FAILED` records as `RENDERING`; a competing delivery cannot claim the same row. A delivery that finds `READY` or another worker’s `RENDERING` row is treated as an idempotent no-op. After render and storage, a conditional update sets `READY`, `fileKey`, `sizeBytes`, `pages`, and `finishedAt`. Processing exceptions attempt to set `FAILED`, `lastError`, and `finishedAt`, and then propagate to the listener container.

The worker does not keep a database transaction open across HTML/PDF rendering or object storage. Claim, success, and failure status changes are separate repository transactions. Claim-path exceptions are also handled: a failure update is attempted only while the row is still `QUEUED` or `FAILED`, so it cannot overwrite a concurrent `RENDERING` worker.

`application.properties` enables listener retries with a configured retry limit and backoff, disables automatic requeue after rejection, and `RabbitMqConfig` republishes exhausted messages to the durable `document-generation.dead-letter.queue` through its dead-letter exchange and binding. This is configured failure handling; the repository does not include a dead-letter replay/operator workflow or an outbox implementation.

Document metadata is committed before RabbitMQ publish. A publish exception is handled by marking the persisted document `FAILED`. There is still a database/queue dual-write window: a process interruption after database commit and before publish can leave a queued row without a message. A transactional outbox would close that gap.

## 7. SeaweedFS and local storage

`DocumentStorage` defines PDF store, read, and delete operations. The default `seaweedfs` Spring profile configures the AWS SDK for Java 2.x S3 client with endpoint, access key, secret key, region, and bucket from environment-backed properties. `SeaweedFsDocumentStorage` checks the bucket at startup and creates it when absent; it stores PDFs with `application/pdf` and a stable `documents/{id}.pdf` object key. It does not silently switch storage providers after a SeaweedFS failure.

`LocalFileDocumentStorage` is available under the explicit `local-storage` profile. It uses a configured local directory, validates resolved keys, and writes through a temporary file with an atomic-move fallback. SeaweedFS is the configured local Compose object store. MinIO is not used.

## 8. MySQL schema, relationships, and indexes

The primary schema is:

- `doc_templates`: current editable template content, unique name, timestamps, type, and current version number.
- `doc_template_versions`: immutable template content snapshots, with a required foreign key to `doc_templates` and a unique `(template_id, version_number)` constraint.
- `documents`: a many-to-one template reference, optional template-version reference, required MySQL JSON request data, JSON template snapshot, status, PDF metadata, errors, and timestamps. Size and page constraints are represented in the entity mapping.

The document history indexes declared in `Document` and in `src/main/resources/db/manual/002_document_history_performance_indexes.sql` are `idx_documents_created_at`, `idx_documents_status_created_at`, `idx_documents_template_created_at`, and `idx_documents_status_template_created_at`. The template-version migration is `src/main/resources/db/manual/001_template_versions_and_document_snapshots.sql`; it backfills existing template versions and document snapshots without deleting records. These are manual SQL migration scripts, not Flyway or Liquibase migrations. The application also currently uses `spring.jpa.hibernate.ddl-auto=update`, so production schema changes still need a controlled migration policy.

## 9. JWT authentication and protected APIs

`SecurityConfig` is stateless and uses Spring Security’s OAuth2 resource-server JWT support. `POST /api/auth/login` validates one application username/password configured through environment-backed `JwtSecurityProperties`; `JwtTokenService` issues a signed HS256 access token with an issuer and configured expiry. The signing key is supplied as Base64 configuration. Basic and form authentication are disabled.

Only `/api/auth/login` and `/actuator/health` are public. Other routes, including template and document APIs, require a valid Bearer token. Authentication and access-denied handlers return structured JSON responses. This is a single configured in-memory application account; per-user persistence, document ownership, and role-based authorization are not implemented.

## 10. Full document-generation flow

1. The frontend signs in through `/api/auth/login`; the in-memory token is attached to subsequent API calls.
2. The user chooses a template and submits a JSON object to `POST /api/documents`.
3. `DocumentCreationServiceImpl` loads the template’s current immutable version and validates the request against its XHTML and placeholders.
4. The service persists the request JSON, template-version foreign key, and full template snapshot as a `QUEUED` document before publishing the RabbitMQ job.
5. `DocumentGenerationConsumer` converts the JSON message and invokes the worker.
6. The worker atomically claims the row as `RENDERING`, loads the document and snapshot, revalidates/prepares data, renders Mustache HTML, converts it to PDF, and counts pages.
7. `DocumentStorage` writes the PDF to SeaweedFS (or the explicitly selected local adapter) and returns a stable file key.
8. The worker updates document metadata and status to `READY`. Failures are recorded as `FAILED` where the conditional state transition succeeds, then propagated for configured RabbitMQ retry/dead-letter handling.
9. The frontend reads paginated history or details. `GET /api/documents/{id}/download` returns `application/pdf` only for a `READY` document and reads bytes through `DocumentStorage`.

The synchronous `POST /api/templates/{id}/pdf` route separately loads and renders a saved template immediately. Draft preview uses a supplied unsaved template and does not create a version.

## 11. Docker Compose architecture and ports

`docker-compose.yml` defines MySQL 8, RabbitMQ with management, SeaweedFS mini mode, the backend, and the frontend on the `document-generation-network`. Named volumes retain MySQL, RabbitMQ, and SeaweedFS data. Services have health checks and backend startup depends on healthy infrastructure; frontend startup depends on backend health.

| Service | Host access | Container port / service address |
| --- | --- | --- |
| Frontend | `http://localhost:3003` by default (`FRONTEND_HOST_PORT`) | Nginx port 80 |
| Backend | `http://localhost:8081` by default (`BACKEND_HOST_PORT`) | API port 8080; Compose service `backend:8080` |
| MySQL | `localhost:3307` by default (`MYSQL_HOST_PORT`) | MySQL port 3306; Compose service `mysql:3306` |
| RabbitMQ AMQP | `localhost:5672` | Compose service `rabbitmq:5672` |
| RabbitMQ management | `http://localhost:15672` | Management port 15672 |
| SeaweedFS S3-compatible API | `http://localhost:8333` | Compose service `seaweedfs:8333` |

The backend connects to dependencies by Compose service names. Nginx proxies `/api/` to `backend:8080` and falls back to `index.html` for SPA routes. Backend and frontend Dockerfiles use multi-stage builds. The backend build and runtime use `eclipse-temurin:27-jdk`; the runtime runs as a non-root user. The frontend uses Node.js 22 for its Vite build and Nginx for serving.

## 12. GitHub Actions CI/CD

The verified project version declarations are Spring Boot 4.2.1 and Java 27 for the backend, with Node.js 22 for frontend builds. Maven artifact version `0.0.1-SNAPSHOT` and frontend package version `1.0.0` are independent release tracks.

GitHub Actions is the only CI/CD platform. `ci.yml` is the event orchestrator for feature/main pushes, pull requests to `main`, and manual workflow dispatch. Backend, Playwright, project-version, and SonarCloud capabilities are reusable workflows (`workflow_call`) invoked by the orchestrator; this keeps one set of build jobs and one set of branch triggers. `commit-message-check.yml` and `pr-title-check.yml` run as focused checks on pushes and PR events. Push and PR concurrency groups are separate so a branch push cannot cancel required PR checks. On a feature push with an open same-repository PR to `main`, the branch-policy job skips duplicate expensive checks; the PR event executes them.

The frontend job uses Node.js 22, installs via `npm ci`, runs `npm test -- --maxWorkers=1`, runs `npm run build` (strict TypeScript plus Vite), and validates the normal Compose file. `backend-ci.yml` sets up Temurin Java 27, makes `mvnw` executable, runs `./mvnw --batch-mode --no-transfer-progress clean verify`, and then runs configured PIT mutation testing. It publishes Surefire, JaCoCo HTML/XML, and PIT artifacts. Compiled Java classes and the JaCoCo XML report are also passed to SonarCloud analysis.

`e2e-ci.yml` validates and builds only the isolated E2E Compose configuration, installs Playwright Chromium and Linux dependencies, type-checks the E2E sources, starts the stack with Compose health/readiness gates, and runs the full Playwright suite three times sequentially. The config sets `retries: 0`; no fixed sleeps are used. Failure handling uploads Playwright reports/traces and captures `ps`/logs only through the `document-generation-e2e` Compose project. Cleanup calls `down --remove-orphans` without `--volumes`, preserving its named volumes and leaving unrelated containers/volumes alone.

`project-version-check.yml` verifies the Spring Boot parent 4.2.1, Java 27, Node.js 22, Docker image versions, and corresponding documentation. Maven `0.0.1-SNAPSHOT` and frontend package `1.0.0` use intentionally independent version tracks; the check validates each format without requiring equality. `commit-message-check.yml` validates conventional commit subjects, ignores ordinary merge commits, and treats a synthetic merge-group event as covered by its constituent PR checks. `pr-title-check.yml` gives a direct actionable message for an invalid title.

The security job uses Trivy for HIGH/CRITICAL dependency findings and Gitleaks for Git-history secret scanning. Required caller check names for branch protection are **Frontend tests and build**, **Backend compilation, tests, JaCoCo, and PIT**, **Isolated Playwright end-to-end suite**, **Project version consistency**, **Dependency and secret scanning**, and **SonarCloud analysis and quality gate**. Commit and PR title checks are separate workflow checks. Remote branch protection was not inspected or changed. There is no Jenkins setup.

`sonarcloud-analysis.yml` uses the SonarScanner for Maven, imports `target/site/jacoco/jacoco.xml`, points Java analysis at compiled classes, and analyzes backend Java and frontend TypeScript. Frontend LCOV coverage is not currently generated/imported. The scanner waits for the SonarCloud quality gate. It requires `SONAR_TOKEN` (secret), `SONAR_ORGANIZATION` (variable), and `SONAR_PROJECT_KEY` (variable) plus a created/imported SonarCloud project. Missing settings cause a clear failure; a green hosted analysis/quality gate has not been verified and is not claimed. SonarSource recommends its Maven scanner for Maven projects ([scanner guidance](https://github.com/SonarSource/sonarqube-scan-action)); SonarCloud’s GitHub integration can expose quality-gate results in GitHub ([official documentation](https://docs.sonarsource.com/sonarqube-cloud/discovering-sonarcloud/integration-with-devops-platforms/github)).

Render deployment stays manual-only, `main`-only, and requires `workflow_dispatch` with `deploy_render=true` after frontend, backend, E2E, version, security, and Sonar checks succeed. It uses the `render-production` environment and `RENDER_API_KEY`, `RENDER_BACKEND_SERVICE_ID`, `RENDER_FRONTEND_SERVICE_ID`, `RENDER_BACKEND_HEALTH_URL`, and `RENDER_FRONTEND_URL`, without storing values in source control. The deployment workflow requests each exact workflow SHA, polls the individual Render deploy until status is live and the reported commit matches, then checks health/availability; HTTP 200 alone is not considered deployment completion. Rollback is redeploying the prior known-good service deployment in Render and checking both URLs. No deployment was run. This workflow change has not yet had a hosted GitHub Actions run.

## 13. Performance testing with 100K records

`scripts/performance/seed-documents-100k.sql` is an additive, repeatable seed script for the separate `document_generation_perf` database and the dataset key `document-history-100k-v1`. It inserts document metadata, template/version relationships, varied statuses and timestamps, and representative file metadata; it does not create PDF files. Its unique seed key/sequence makes reruns idempotent for that dataset.

`DocumentHistoryMySqlPerformanceTest` is opt-in through `-Ddocument.performance.mysql=true`. It targets only `document_generation_perf`, sets Hibernate DDL generation to `none`, disables Rabbit listeners, verifies the expected seed count and history indexes, and checks MySQL `EXPLAIN` for the unfiltered and combined filter queries. It performs 5 warm-up and 30 measured MockMvc requests for each scenario: unfiltered page size 100, and `READY` plus template and date filters at page size 100. It prints average and p95 latency. Credentials are external through `DOCUMENT_PERF_DB_USERNAME` and `DOCUMENT_PERF_DB_PASSWORD`. The normal H2 history performance test remains separate. The benchmark does not seed or mutate records while it runs.

## 14. Known limitations and production considerations

- No AWS resources have been provisioned and no AWS deployment is implemented here. TLS termination, production secret management, service identities, backups, monitoring, scaling, and deployment rollback need a separate deployment design and runbook.
- Database persistence and RabbitMQ publish are not atomic. The queued-record/message gap requires a transactional outbox or equivalent recovery process for stronger delivery guarantees.
- The RabbitMQ dead-letter queue is configured, but no dead-letter inspection/replay workflow is implemented.
- A document whose database status is `READY` but whose object is missing remains `READY`; download reports the storage/object failure, but no repair or reconciliation process changes its status.
- A single environment-configured application account is used. There are no persisted users, document ownership checks, or multi-tenant authorization rules.
- `ddl-auto=update` is enabled and SQL migrations are manual. Production schema evolution should use a controlled, reviewed migration process and should not rely on automatic Hibernate DDL updates.
- The RabbitMQ listener runs within the backend application. It is not a separately deployable worker service.
- Frontend component/unit tests use Vitest and browser E2E tests use Playwright against the isolated Docker stack. Optional MySQL and live SeaweedFS integration tests require their external services and environment configuration.
- The local filesystem adapter is available for explicit local use; it is not a distributed or production object store.
- Production hardening should include payload/template size limits, rate limiting, TLS, retention and deletion policy, queue/DLQ operations, object/database reconciliation, observability, and restore-tested backups.
