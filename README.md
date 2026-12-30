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
- **Planned:** Store and retrieve generated PDFs using MinIO.
- **Planned:** Process long-running generation requests through RabbitMQ.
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
| Messaging and storage | RabbitMQ, MinIO | Planned |
| Security | Spring Security, JWT | Spring Security dependency present; JWT flow planned |
| Frontend | React, TypeScript, HTML, CSS | Planned |
| Delivery | Git/GitHub, Docker Compose, GitHub Actions, Jenkins, AWS | Planned |

## Architecture overview

The intended architecture has a React client calling a Spring Boot REST API. The API validates requests and delegates template and generation work to services. Spring Data JPA persists template metadata and content in MySQL. The PDF endpoint loads a template, sends HTML/CSS and caller JSON to a Mustache-style `TemplateRenderer`, then passes the rendered XHTML to the separate `PdfRenderer` adapter backed by Flying Saucer and OpenPDF. It returns the PDF bytes directly. Asynchronous generation through RabbitMQ, storage in MinIO, and JWT protection remain planned.

**Implemented today:** the Spring Boot Maven project, package skeleton, MySQL properties, `DocTemplate` entity, `TemplateType` enum, template CRUD REST API, Mustache-style template rendering, and synchronous PDF generation. The frontend, queue, object storage, and JWT workflow remain planned.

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

MySQL database `document_generation` is configured in `src/main/resources/application.properties`; Hibernate schema update is enabled. The `doc_templates` table stores `DocTemplate` records: unique name, enum type, HTML, CSS, sample JSON text, and creation/update timestamps. Template CRUD was manually verified against MySQL; the final verified table record count was **1**. Additional entities such as generated-document jobs and user accounts are **planned**.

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

The PDF endpoint takes the JSON document data as its request body; it does not use the template's stored `sampleData` unless the caller sends that value. The renderer supports escaped `{{property}}` placeholders, dotted nested names such as `{{customer.name}}`, and repeating `{{#items}}...{{/items}}` sections. Missing values render as empty text. Malformed JSON returns `400 Bad Request`, invalid Mustache sections return `422 Unprocessable Entity`, and PDF conversion failures return `500 Internal Server Error`. Template routes are currently public while JWT authentication remains planned. Asynchronous generation and generated-file storage are not implemented. Additional initial design proposals are in [docs/design.md](docs/design.md).

## Local setup

Prerequisites: a compatible JDK (the project currently declares Java 27), Maven or the included Maven wrapper, and MySQL.

1. Create a MySQL database named `document_generation`.
2. Set `DB_PASSWORD` in the shell/environment used to launch the application. Do not put the password in source control.
3. Confirm the configured URL and username in `src/main/resources/application.properties` match the local MySQL setup.
4. From the project root, compile with `./mvnw.cmd compile` on Windows or `./mvnw compile` on Unix-like systems.

The current properties expect MySQL at `localhost:3306` and username `root`. No Docker Compose file is present yet.

## Running

With MySQL available and `DB_PASSWORD` set, run `./mvnw.cmd spring-boot:run` on Windows or `./mvnw spring-boot:run` on Unix-like systems. The configured application uses port 8080 by default. Startup and database connectivity depend on the local MySQL service and credentials.

## Testing

Run `./mvnw.cmd clean test` on Windows or `./mvnw clean test` on Unix-like systems. The full `clean test` run executed 19 tests: **18 passed, 0 failures, 1 error**. All CRUD service, DTO validation, Mustache rendering, PDF adapter, and orchestration tests passed; the pre-existing Spring application-context test could not authenticate to local MySQL (`Access denied for user 'root'@'localhost'`). The `clean compile` command completed with **BUILD SUCCESS**. PDF bytes were generated and checked in a unit test; the full suite remains blocked by the local credential mismatch.

## Docker and CI/CD

Docker Compose, a container image, GitHub Actions, and Jenkins pipelines are **planned** and are not currently present. The intended pipeline will compile and test on changes, build a container image, and publish/deploy it using secrets managed by the CI environment.

## AWS deployment plan

**Planned:** deploy the Spring Boot API and generation worker as container workloads (for example, ECS), use managed MySQL (RDS), managed RabbitMQ (Amazon MQ), and S3-compatible object storage (or MinIO where operationally appropriate). Put secrets in AWS Secrets Manager or Parameter Store, serve the frontend through a static hosting/CDN setup, and configure TLS, logs, health checks, backups, and least-privilege IAM. This deployment has not been provisioned or tested.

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
- [x] 18 CRUD, validation, rendering, and PDF tests passed; clean compile: BUILD SUCCESS.
- [ ] Full clean test suite: 1 existing context-load test errors on local MySQL authentication; 18 other tests pass.
- [ ] React/TypeScript frontend.
- [ ] RabbitMQ processing and MinIO storage.
- [ ] Security/JWT flow.
- [ ] Docker Compose and CI/CD.
- [ ] AWS deployment and verification.
- [x] GitHub repository initialized and project commits pushed.

Latest recorded Git commit: `706f1c7`.
