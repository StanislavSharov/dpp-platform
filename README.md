DPP Platform
Digital Product Passport Management System







A full-stack, multi-tenant platform for creating, validating, managing and publishing Digital Product Passports (DPPs).

Designed to help organizations turn structured product information into shareable digital passports through schema-driven editing, product traceability, CSV imports and optional AI-assisted data mapping.

Project status: Portfolio MVP under active development. Hosted deployment is in preparation.

Features · Architecture · Technology stack · Run locally · Tests
Overview
DPP Platform gives organizations a workspace for managing product records and turning structured product information into digital passports. Users can create and edit drafts, validate them against versioned JSON schemas, publish passports, and share published information through a public link or QR code.

The project explores Digital Product Passport workflows; it does not claim certification or full compliance with any particular regulatory standard.
Features
- Organization workspaces: multi-tenant access control and organization-scoped data.
- Identity and access management: email verification, JWT access tokens, rotating refresh tokens, and organization roles (Owner, Admin, Editor, Viewer).
- Product catalog: products, batches, individual items and battery-specific product data.
- Schema management: versioned JSON schemas and system-administrator controls.
- Passport authoring: schema-driven forms, JSON editing, drafts, validation and publication.
- Public passports: public read-only passport pages and QR-code sharing.
- CSV imports: file previews, manual column mapping and background bulk-import jobs.
- AI-assisted mapping: optional OpenAI-powered suggestions, validated on the server and reviewed by the user before application.
<!-- Add the following section after capturing real screenshots with synthetic data.

## Screenshots

| Product catalog | Passport editor |
| --- | --- |
| ![Product catalog](assets/screenshots/product-catalog.png) | ![Passport editor](assets/screenshots/passport-editor.png) |

| AI-assisted CSV mapping | Published passport |
| --- | --- |
| ![CSV mapping](assets/screenshots/csv-mapping.png) | ![Published passport](assets/screenshots/public-passport.png) |

### QR-code sharing and team management

| QR sharing | Team management |
| --- | --- |
| ![QR sharing](assets/screenshots/qr-sharing.png) | ![Team management](assets/screenshots/team-management.png) |

-->Architecture
```mermaid
flowchart TD
    Browser[React + TypeScript SPA]
    API[Spring Boot REST API]
    Auth[Spring Security / JWT / organization roles]
    Services[Product, passport, schema and import services]
    DB[(PostgreSQL)]
    Files[Local import file storage]
    AI[OpenAI Responses API]
    Mail[SMTP provider]

    Browser -->|HTTP / JSON| API
    API --> Auth
    Auth --> Services
    Services -->|Spring Data JPA| DB
    Services --> Files
    Services -->|Optional mapping suggestions| AI
    Services -->|Email verification| Mail
```
The backend is organized into domain-focused modules with API, application, domain and persistence packages where appropriate. The frontend is a React SPA with feature-oriented modules and TanStack Query for server state.
Technology stack
Backend	Frontend	Data and tooling
Java 21	React 19	PostgreSQL 18
Spring Boot 4.1	TypeScript	Flyway
Spring Security	Vite	Docker Compose
Spring Data JPA / Hibernate	TanStack Query	Maven Wrapper
JSON Schema Validator	React Hook Form / Zod	JUnit / Testcontainers / Vitest
OpenAI Responses API / SMTP	React Router	npm


Repository structure
.
├── apps/
│   ├── dpp-api/             # Spring Boot API
│   │   ├── src/main/java/   # Domain-focused backend modules
│   │   ├── src/main/resources/
│   │   │   └── db/migration/ # Flyway migrations
│   │   ├── src/test/        # Backend tests
│   │   └── pom.xml
│   └── web/                 # React / TypeScript frontend
│       ├── auth/            # Authentication and session handling
│       ├── src/             # Pages, features and shared UI
│       ├── tests/           # Frontend tests
│       └── package.json
└── compose.yaml             # Local PostgreSQL service
Run locally
Prerequisites
- Java 21
- Node.js 22.12+ (or a compatible later LTS release) and npm
- Docker with Docker Compose
- OpenSSL for local RSA key generation
- SMTP credentials for a mail provider if testing registration and verification
Run the following examples from the repository root in Bash (Git Bash on Windows is also an option). Use local-only credentials, never production secrets.
1. Start PostgreSQL
Create a local .env next to compose.yaml:
DB_PASSWORD='REPLACE_WITH_A_NEW_LOCAL_PASSWORD'
Do not commit this file. Then run:
docker compose up -d postgres
The default local database is dpp_platform, user dpp_user, listening on 127.0.0.1:5433. Docker Compose only applies its initial database password when creating a fresh database volume. For an existing volume, use the actual database password or rotate it separately; do not delete the volume to change a password.
2. Generate local JWT signing keys
mkdir -p apps/dpp-api/.local-keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out apps/dpp-api/.local-keys/private.pem
openssl pkey -in apps/dpp-api/.local-keys/private.pem -pubout \
  -out apps/dpp-api/.local-keys/public.pem
Keep the private key outside Git and restrict its file permissions. The private key must be PKCS#8 and the public key X.509/SPKI PEM.
3. Configure and run the backend
In IntelliJ IDEA, create a Spring Boot run configuration with the repository root as the working directory. Supply the following environment variables (example values only):
Variable	Local example or description
DB_URL	jdbc:postgresql://localhost:5433/dpp_platform
DB_USER	dpp_user
DB_PASSWORD	Same local database password used above
JWT_PRIVATE_KEY	file:./apps/dpp-api/.local-keys/private.pem
JWT_PUBLIC_KEY	file:./apps/dpp-api/.local-keys/public.pem
SMTP_HOST	Your SMTP provider's hostname
SMTP_PORT	587
SMTP_USERNAME	Your SMTP username
SMTP_PASSWORD	Your SMTP password or app-specific credential
SMTP_FROM	A sender address authorized by your provider
FRONTEND_BASE_URL	http://localhost:5173
OPENAI_API_KEY	Optional; leave unset to disable AI mapping
OPENAI_MODEL	Optional; set to a supported model available to your API project


Alternatively, set these variables in the shell before starting the API using the Maven Wrapper. When starting from apps/dpp-api, adjust the JWT file paths to file:./.local-keys/private.pem and file:./.local-keys/public.pem, or use absolute file URIs.
cd apps/dpp-api
./mvnw spring-boot:run
On Windows PowerShell, use .\mvnw.cmd spring-boot:run from the backend directory after configuring the environment variables.

The API listens on port 8080. Flyway applies the database migrations at startup. Email verification requires a working SMTP configuration.
4. Run the frontend
In a separate terminal, from the repository root:
cd apps/web
npm ci
npm run dev
Open http://localhost:5173. Vite proxies /api requests to the local backend on port 8080.
Typical workflow
1. Register and verify an email address, then sign in.
2. Create or join an organization.
3. Choose a product category and create a product record.
4. Create a passport draft against an available schema version.
5. Enter product information manually or import CSV data. Optionally request AI-assisted column mapping and review the suggestions.
6. Validate the draft and publish the passport.
7. Open the public passport page or share its QR code.
Category and schema administration is restricted to system administrators. A fresh database may require an administrator and catalog/schema setup before this workflow can be completed.
Tests and build
Backend tests (Docker must be available for Testcontainers):
cd apps/dpp-api
./mvnw test
Frontend checks (from the repository root, in a separate terminal):
cd apps/web
npm ci
npm run test
npm run typecheck
npm run lint
npm run build
The repository includes backend integration and authorization tests, and frontend tests for session handling, catalog and passport workflows. Some frontend regression fixtures need updating after recent UI and API changes. A fresh full test run is required before claiming a passing release.
Security and production readiness
Implemented safeguards include server-side organization/role checks, password hashing, signed JWTs, hashed refresh tokens with rotation, input validation, and server-side OpenAI integration. Published passport content is intentionally public.

Before an unrestricted public deployment, remaining work includes cookie-endpoint CSRF protection, AI usage quotas, request and import limits, dependency scanning, production HTTPS and security headers, backups and end-to-end testing. Use dedicated production credentials and private database networking.

AI is optional. CSV column names and sample values are sent to the configured AI provider only when AI suggestions are requested. Do not use confidential or personal data in demonstration imports. Model output is a suggestion, not an automatic database mutation.
Roadmap
- Deploy the MVP to a Linux VPS with HTTPS and restricted demonstration access.
- Complete frontend regression tests and production security hardening.
- Add stronger AI and import usage controls.
- Prepare repeatable deployment and a later migration to AWS
