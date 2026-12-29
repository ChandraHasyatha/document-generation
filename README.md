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
- **Planned:** Create, read, update, and delete templates through an API and UI.
- **Planned:** Preview templates and validate their sample data.
- **Planned:** Generate PDFs from a template and request data.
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
| Persistence | Spring Data JPA, MySQL | MySQL configuration and template entity implemented; database integration not verified |
| Rendering | Thymeleaf, Flying Saucer / OpenPDF | Planned; dependencies and flow not implemented |
| Messaging and storage | RabbitMQ, MinIO | Planned |
| Security | Spring Security, JWT | Spring Security dependency present; JWT flow planned |
| Frontend | React, TypeScript, HTML, CSS | Planned |
| Delivery | Git/GitHub, Docker Compose, GitHub Actions, Jenkins, AWS | Planned |

## Architecture overview

The intended architecture has a React client calling a Spring Boot REST API. The API validates requests and delegates template and generation work to services. Spring Data JPA persists template metadata and content in MySQL. A PDF rendering component will combine template HTML/CSS with input data. For asynchronous generation, the API will publish a job to RabbitMQ; a worker will render the PDF and store it in MinIO. Authentication and authorization will protect the API.

**Implemented today:** the Spring Boot Maven project, package skeleton, MySQL properties, `DocTemplate` entity, and `TemplateType` enum. The frontend, API operations, rendering, queue, object storage, and JWT workflow remain planned.

## Folder structure

```text
src/main/java/com/growfin/document_generation/
  config/       # application configuration (planned)
  controller/   # REST endpoints (planned)
  dto/          # API request/response models (planned)
  entity/       # JPA entities; DocTemplate and TemplateType implemented
  exception/    # exception handling (planned)
  integration/  # external integrations (planned)
  repository/   # persistence interfaces (planned)
  service/      # application and domain logic (planned)
src/main/resources/
  application.properties
  static/       # Spring static assets (currently empty)
  templates/    # server-side templates (currently empty)
frontend/       # React/TypeScript app (planned; not present yet)
docs/design.md  # initial system design
```

## Database overview

MySQL database `document_generation` is configured in `src/main/resources/application.properties`; Hibernate schema update is enabled. The first entity is `DocTemplate`: unique name, enum type, HTML, CSS, sample JSON text, and creation/update timestamps. Additional entities such as generated-document jobs and user accounts are **planned**. No repository or database integration behavior is implemented yet.

## API overview

No application endpoints are implemented yet. Initial proposed contracts are documented in [docs/design.md](docs/design.md). Planned API areas include template management, PDF generation, generated-document status/download, and authentication.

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

Run `./mvnw.cmd test` on Windows or `./mvnw test` on Unix-like systems. The project contains a Spring Boot application test; entity-specific tests and database integration tests are **planned**. The local `clean compile` command was verified with Java 27.0.1.1 and Maven 3.10.2 and completed with **BUILD SUCCESS**. This compile result does not verify database integration or PDF generation.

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
- [ ] Template repository, service, and API.
- [ ] React/TypeScript frontend.
- [ ] HTML/CSS rendering and PDF generation.
- [ ] RabbitMQ processing and MinIO storage.
- [ ] Security/JWT flow.
- [ ] Docker Compose and CI/CD.
- [ ] AWS deployment and verification.
- [ ] GitHub repository initialization and push.
