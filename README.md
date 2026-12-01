# DPP Platform

**Digital Product Passport Management System**

![Java 21](https://img.shields.io/badge/Java-21-E76F00?style=flat-square)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-61DAFB?style=flat-square&logo=react&logoColor=20232A)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=flat-square&logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-336791?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white)
![OpenAI API](https://img.shields.io/badge/OpenAI_API-202123?style=flat-square)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white)

A full-stack, multi-tenant platform for creating, validating and publishing Digital Product Passports. It connects product records with versioned JSON schemas, guided passport authoring and CSV imports, with optional AI-assisted column mapping.

**Status:** Portfolio project under active development. Hosted deployment is in preparation.

[Features](#key-features) / [Architecture](#system-architecture) / [Local setup](#getting-started) / [Testing](#testing)

## Overview

Organizations manage their products, manufacturing batches and individual items in an isolated workspace. A guided wizard turns manually entered, existing product or CSV data into a passport draft; users validate it against a fixed schema version before publishing a public page and sharing its QR code.

The project demonstrates Java full-stack engineering across authentication, authorization, relational and JSON data, transactional workflows and external integrations. It explores DPP workflows without claiming regulatory certification.

## Screenshots

Real captures from the local development application. Click an image to view it at full size. Some navigation labels reflect an earlier UI revision; the QR code points to a local development URL.

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="assets/screenshots/dashboard.png"><img src="assets/screenshots/dashboard.png" alt="Workspace overview" width="100%" /></a><br />
      <strong>Workspace overview</strong><br />Account and active organization workspace.
    </td>
    <td width="50%" valign="top">
      <a href="assets/screenshots/team-management.png"><img src="assets/screenshots/team-management.png" alt="Team management" width="100%" /></a><br />
      <strong>Team management</strong><br />Organization membership and role management.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <a href="assets/screenshots/csv-mapping.png"><img src="assets/screenshots/csv-mapping.png" alt="AI-assisted CSV mapping" width="100%" /></a><br />
      <strong>AI-assisted CSV mapping</strong><br />Review recommendations before applying column mappings.
    </td>
    <td width="50%" valign="top">
      <a href="assets/screenshots/public-passport.png"><img src="assets/screenshots/public-passport.png" alt="Public Digital Product Passport" width="100%" /></a><br />
      <strong>Public Digital Product Passport</strong><br />Published battery specifications in a public read-only view.
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <a href="assets/screenshots/qr-sharing.png"><img src="assets/screenshots/qr-sharing.png" alt="Publication and QR sharing" width="75%" /></a><br />
      <strong>Publication and QR sharing</strong><br />Public passport links and downloadable QR codes.
    </td>
  </tr>
</table>

## Key Features

- **Organization workspaces:** multi-tenant organization and team management with `OWNER`, `EDITOR` and `VIEWER` roles; separate `SYSTEM_ADMIN` privileges for global administration.
- **Authentication:** email verification, RSA-signed JWT access tokens, rotating refresh tokens and session revocation.
- **Product catalog:** products, manufacturing batches, individual items and battery-specific chemistry, voltage, capacity and energy data.
- **Schema management:** immutable JSON Schema versions and server-side validation, with dynamic forms for supported schema structures and an Advanced JSON editor.
- **Passport lifecycle:** guided creation, Product Data prefill, editable drafts, validation and publication. Publishing replaces the current public payload and removes the published draft.
- **Public sharing:** read-only passport pages accessible without sign-in, public links and downloadable QR codes.
- **CSV workflows:** single-product draft import with preview and mapping review; background bulk imports that create products and drafts with job-status tracking.
- **AI-assisted mapping:** optional suggestions from the OpenAI Responses API, checked against allowed fields and reviewed by the user before application.

Additional fields are preserved in draft JSON. Strict schema rules still apply: fields forbidden by the selected version block validation. Published payloads, including permitted additional fields, are public.

## System Architecture

A **modular monolith**: one Spring Boot application with domain-oriented modules, a React SPA and PostgreSQL. The CSV worker runs inside the backend; Docker Compose currently provides the local database.

```mermaid
flowchart LR
    subgraph Client["Client"]
        UI["React + TypeScript"]
    end

    subgraph Backend["Spring Boot / Modular Monolith"]
        direction TB
        API["REST API / Spring Security<br/>JWT authentication<br/>Organization-level authorization"]
        Modules["Business modules<br/>Catalog / Passports / Schemas / Identity"]
        Worker["Background CSV import worker"]
        JPA["Spring Data JPA / Hibernate"]
        Flyway["Flyway migrations"]
        API --> Modules
        Worker --> Modules
        Modules --> JPA
    end

    subgraph Infrastructure["Data & Integrations"]
        DB[("PostgreSQL")]
        Files["Local CSV file storage"]
        AI["OpenAI Responses API"]
        SMTP["SMTP provider"]
    end

    UI -->|HTTP / JSON| API
    JPA --> DB
    Flyway --> DB
    Worker -->|Claim persisted jobs| DB
    Worker -->|Read uploads| Files
    Modules -->|Store uploads| Files
    Modules -->|Mapping suggestions| AI
    Modules -->|Email verification| SMTP

    classDef client fill:#EAF3FC,stroke:#3178C6,color:#172B4D;
    classDef backend fill:#F0F7EC,stroke:#6B9651,color:#20351A;
    classDef external fill:#F5F6F8,stroke:#8793A1,color:#263238;
    class UI client;
    class API,Modules,Worker,JPA,Flyway backend;
    class DB,Files,AI,SMTP external;
```

## Technology Stack

Versions below reflect the Maven configuration, npm lockfile and Compose image.

| Category | Technologies |
| --- | --- |
| Backend | Java **21**, Spring Boot **4.1.1**, Spring MVC, Spring Data JPA / Hibernate, Bean Validation |
| Frontend | React **19.3.0**, TypeScript **6.0.3**, Vite **8.3.1**, React Router **8.5.2**, TanStack Query **5.108.0**, React Hook Form, Zod |
| Database | PostgreSQL **18.6**, JSONB, Flyway migrations |
| Security | Spring Security, OAuth2 Resource Server, RSA-signed JWTs, hashed refresh tokens, organization roles |
| AI Integration | OpenAI **Responses API**, Spring RestClient, structured JSON output validation |
| Testing | JUnit, Mockito, Spring MockMvc, Testcontainers / PostgreSQL, Vitest **4.1.12**, React Testing Library |
| Development Tools | Maven Wrapper, npm, Docker Compose, OpenSSL, Oxlint |

## Engineering Highlights

| Decision | Practical value |
| --- | --- |
| Domain-oriented modules | API, application, domain and persistence packages keep responsibilities close to each business capability. |
| Stateless JWT authentication | RSA signatures and issuer/audience checks validate access tokens without a server-side HTTP session. Refresh sessions are persisted separately. |
| Hashed, rotating refresh tokens | Only SHA-256 token hashes are stored; successful refresh revokes the old token and issues a new one. |
| Tenant isolation and server authorization | Organization-scoped lookups and method-level permission checks enforce access independently of UI visibility. |
| Transactions and concurrency control | Transactional publication/import flows prevent partial writes; optimistic versions and targeted database locks protect concurrent changes. |
| Immutable schema versions | Each draft references an explicit validation contract; later schema versions do not rewrite it. |
| Persistent background import jobs | A scheduled worker claims jobs, rechecks the author's permissions and records completion or failure outside the upload request. |
| Validated AI suggestions | Structured output, allowed-field checks and duplicate detection keep provider responses within the mapping contract. |
| Flyway and Testcontainers | Versioned SQL migrations and tests against disposable PostgreSQL databases exercise persistence, authorization and lifecycle behavior. |

## Repository Structure

```text
.
|-- apps/
|   |-- dpp-api/
|   |   |-- src/main/java/com/stanislavsharov/dpp/
|   |   |   `-- auth, organization, product, passportdraft, bulkimport, ...
|   |   |-- src/main/resources/db/migration/
|   |   |-- src/test/
|   |   `-- pom.xml
|   `-- web/
|       |-- auth/                 # Authentication and session handling
|       |-- src/                  # Feature modules, routes and shared UI
|       |-- tests/
|       `-- package.json
|-- assets/screenshots/           # Portfolio screenshot assets
|-- compose.yaml                  # Local PostgreSQL service
`-- README.md
```

## Getting Started

### Prerequisites

- **Java 21** and **Node.js 22.22+** (or a compatible newer LTS) with npm.
- **Docker Engine/Desktop with Compose**; Docker is also required for integration tests.
- **OpenSSL** for local RSA keys and an **SMTP account with STARTTLS** for email verification.
- An OpenAI API key only if you want to use AI mapping.

The commands below use **Bash** (including Git Bash on Windows), starting at the repository root.

### 1. Configure the local environment

Create an untracked `.env` in the repository root. Replace every placeholder with your own local configuration:

```dotenv
DB_URL=jdbc:postgresql://localhost:5433/dpp_platform
DB_USER=dpp_user
DB_PASSWORD='REPLACE_WITH_A_LOCAL_DATABASE_PASSWORD'
JWT_PRIVATE_KEY=file:./.local-keys/private.pem
JWT_PUBLIC_KEY=file:./.local-keys/public.pem
SMTP_HOST=REPLACE_WITH_SMTP_HOST
SMTP_PORT=587
SMTP_USERNAME=REPLACE_WITH_SMTP_USERNAME
SMTP_PASSWORD='REPLACE_WITH_SMTP_PASSWORD'
SMTP_FROM=REPLACE_WITH_AUTHORIZED_SENDER
FRONTEND_BASE_URL=http://localhost:5173
# Optional: uncomment both to enable AI suggestions.
# OPENAI_API_KEY=REPLACE_WITH_OPENAI_API_KEY
# OPENAI_MODEL=REPLACE_WITH_A_SUPPORTED_MODEL
```

Compose reads `.env`; Spring Boot does **not** automatically load it. Export it in the backend terminal, or supply the same variables in your IDE run configuration. Never commit credentials or private keys.

### 2. Start PostgreSQL and generate signing keys

```bash
docker compose up -d postgres

mkdir -p apps/dpp-api/.local-keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out apps/dpp-api/.local-keys/private.pem
openssl pkey -in apps/dpp-api/.local-keys/private.pem -pubout \
  -out apps/dpp-api/.local-keys/public.pem
```

PostgreSQL is exposed locally at `127.0.0.1:5433`, with database `dpp_platform` and user `dpp_user`. Use the existing database password if the Docker volume was initialized earlier; changing `.env` does not rotate that password. Generate keys only once and restrict access to the private key.

### 3. Start the backend

From the repository root, load your own trusted `.env` and run:

```bash
set -a
source .env
set +a
cd apps/dpp-api
./mvnw spring-boot:run
```

The example JWT paths are relative to **`apps/dpp-api`**, which must also be the working directory when using these values in an IDE. The API runs at `http://localhost:8080`; Flyway applies migrations at startup.

On PowerShell, configure the same environment variables in your terminal or IDE, then run:

```powershell
cd apps/dpp-api
.\mvnw.cmd spring-boot:run
```

### 4. Start the frontend

In a separate terminal, from the repository root:

```bash
cd apps/web
npm ci
npm run dev
```

Open **http://localhost:5173**. Vite proxies `/api` requests to port `8080`.

Register, verify your email and create an organization. Passport creation requires a schema version matching the product category. A fresh database has no seeded administrator account or passport schemas: provision a local `SYSTEM_ADMIN` role for a registered user, then create a schema and version through system administration. Organization ownership alone does not grant global schema administration.

## Testing

Run backend tests and package the application (Docker must be running):

```bash
cd apps/dpp-api
./mvnw verify
```

Use `.\mvnw.cmd verify` on PowerShell. Backend tests cover authorization, tenant isolation, draft validation/publication, concurrency, CSV imports and migrations; integration tests use Testcontainers.

Run frontend checks from the repository root:

```bash
cd apps/web
npm ci
npm test
npm run typecheck
npx tsc -p tsconfig.test.json --noEmit
npm run lint
npm run build
```

Frontend tests cover session handling, catalog workflows, passport creation and editor data preservation. Test commands are provided for reproducibility; this README does not assert a current all-green run or a coverage percentage.
