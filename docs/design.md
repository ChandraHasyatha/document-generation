# System Design — Document Generation (PDF)

> This document describes the initial target design. Sections marked **Planned** are not yet implemented. The current implementation is limited to the initialized Spring Boot project, its MySQL properties/package skeleton, and the initial template entity.

## Problem statement

Teams need a consistent way to define reusable business document layouts and produce PDFs from structured data. The application will centralize template content and provide a repeatable, auditable generation flow.

## Requirements

### Functional requirements

- **In progress:** Represent invoice and certificate templates with HTML, CSS, sample data, and timestamps.
- **Planned:** Manage templates with create/read/update/delete operations and preview rendered output.
- **Planned:** Accept generation requests containing a template identifier and document data.
- **Planned:** Produce and retrieve a PDF, including status for asynchronous work.
- **Planned:** Authenticate users and protect template/generation operations.

### Non-functional requirements

- Keep controllers, application services, persistence, rendering, and integrations independently testable.
- Validate request data and provide stable error responses.
- Keep secrets out of source control and use least-privilege access.
- Make generation work observable and resilient to transient integration failures.
- Allow rendering workers and API instances to scale independently.

## High-level component architecture

**Planned:** React/TypeScript frontend → Spring Boot REST API → application services. Template services use Spring Data JPA repositories and MySQL. Generation services use a renderer adapter (Thymeleaf plus Flying Saucer/OpenPDF), and can submit jobs to RabbitMQ. A worker renders documents and writes PDF objects to MinIO; metadata/status is held in MySQL. Spring Security with JWT protects API routes.

**Implemented:** Spring Boot application and package skeleton; MySQL properties; first JPA entity work. There is no implemented API, frontend, renderer, queue, object-store integration, or JWT authentication flow at this stage.

## Request and PDF generation data flow

**Planned flow:**

1. Client submits a generation request with a template ID and validated data.
2. API authenticates the caller and validates the request and template availability.
3. API records a generation job and publishes its identifier to RabbitMQ.
4. A worker loads the template, merges data into HTML, applies CSS, and renders a PDF.
5. Worker stores the PDF in MinIO and updates the job status/object reference in MySQL.
6. Client checks job status and receives an authorized download link or streams the PDF through the API.

Queue publication and database updates should be made reliable (for example, an outbox approach if needed) before claiming durable job delivery. The flow is not implemented yet.

## Initial database entities and relationships

- **DocTemplate (initial entity):** `id`, unique `name`, `type` (`INVOICE` or `CERTIFICATE`), `html`, `css`, `sampleData`, `createdAt`, `updatedAt`.
- **GeneratedDocument (planned):** job ID, template reference, status, object key, timestamps, and error summary. Many generated documents may use one template.
- **User (planned):** identity and authorization information, subject to the chosen authentication approach.

Only `DocTemplate` is in scope for the current implementation step. No relationship to a generation entity is currently defined.

## Proposed API contracts

These are proposed, not implemented. Exact DTOs and status codes will be finalized with the API implementation.

| Method and path | Purpose | Example payload/result |
| --- | --- | --- |
| `POST /api/templates` | Create a template | `{name, type, html, css, sampleData}` → template representation |
| `GET /api/templates` | List templates, optionally filter by type | List of template summaries |
| `GET /api/templates/{id}` | Read template | Template representation |
| `PUT /api/templates/{id}` | Update template | Updated template representation |
| `DELETE /api/templates/{id}` | Delete template | No content on success |
| `POST /api/documents` | Request PDF generation | `{templateId, data}` → `{jobId, status}` |
| `GET /api/documents/{jobId}` | Check generation status | `{jobId, status, downloadUrl?}` |
| `GET /api/documents/{jobId}/download` | Download generated PDF | `application/pdf` response |

## Technology choices and reasons

- **Java / Spring Boot / Maven:** established backend stack and dependency/build management already selected for the project.
- **Spring Data JPA / MySQL:** relational persistence for template metadata and generation state; MySQL properties already exist.
- **Thymeleaf and Flying Saucer/OpenPDF:** planned HTML template processing and PDF rendering path; not yet configured or verified.
- **RabbitMQ:** planned queue for decoupling request handling from potentially slow rendering.
- **MinIO:** planned S3-compatible object storage for generated PDFs.
- **React / TypeScript:** planned client UI with typed API interaction.
- **Spring Security / JWT:** planned API authentication and authorization; security dependency exists, but the flow is not implemented.

## SOLID principles and patterns planned

- **Single Responsibility:** controllers translate HTTP, services coordinate use cases, repositories persist, and renderer/storage adapters integrate external systems.
- **Open/Closed and Dependency Inversion:** define interfaces around rendering, message publishing, and object storage so implementations can be replaced.
- **Interface Segregation:** keep integration interfaces narrow and use-case focused.
- **Liskov Substitution:** implementations of each integration interface should preserve its documented behavior.
- **Strategy:** select rendering behavior by supported template/document type if implementations diverge.
- **Adapter:** wrap PDF, RabbitMQ, and MinIO libraries behind application-owned interfaces.
- **Repository:** isolate persistence access through Spring Data repositories.

These are design intentions, not evidence that those abstractions have been implemented.

## Security considerations

- Keep DB, JWT, RabbitMQ, and object-storage credentials outside source control.
- Validate and constrain template and generation inputs; treat HTML/CSS and user data as untrusted.
- Protect endpoints with authentication and role/ownership checks; use short-lived signed download URLs or authorized streaming.
- Use TLS in deployed environments, least-privilege service identities, and avoid logging document contents or secrets.
- Define limits for template size and generation payloads to reduce resource abuse.

## Failure handling and retry strategy

**Planned:** return consistent validation and server errors from the API; record a terminal or retryable status for each generation job; retry transient queue, database, and storage failures with bounded exponential backoff; route repeatedly failing messages to a dead-letter queue; make worker processing idempotent using job IDs; and retain diagnostic logs without sensitive payloads. Retry limits and timeout values remain to be selected and tested.

## Scalability considerations

**Planned:** keep API and worker processes stateless where practical; scale workers horizontally based on queue depth; store PDF bytes in object storage rather than MySQL; add indexes for template lookup and job status; and apply retention policies to generated files. Capacity and performance targets have not yet been measured.

## Deployment architecture

**Planned:** Docker Compose for local MySQL, RabbitMQ, and MinIO; CI with GitHub Actions and/or Jenkins for build and test; container deployment to AWS (for example ECS), managed MySQL through RDS, Amazon MQ for RabbitMQ, and suitable object storage. Use AWS Secrets Manager/Parameter Store, TLS, health checks, backups, and centralized logs. No containers, pipeline, or AWS resources are currently implemented or deployed.
