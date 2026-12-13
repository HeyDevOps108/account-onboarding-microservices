# AGENTS.md - Northbridge Bank Onboarding System

This document helps AI agents and new engineers understand the codebase without re-exploring it.

## Purpose

This is an event-driven microservices platform for current-account onboarding at Northbridge Bank. It handles the end-to-end lifecycle of customer account applications using Spring Boot services communicating asynchronously via Apache Kafka, with workflow orchestration managed by Camunda 8 (Zeebe-based BPMN processes).

**Target users:** Bank operations teams, customers applying for current accounts, and developers maintaining the platform.

## Tech Stack

| Component | Version | Purpose |
|-----------|---------|---------|
| Java | 21 | Runtime language |
| Spring Boot | 4.1.0 | Application framework |
| Camunda 8 SDK | 8.9.12 | BPMN workflow orchestration |
| Spring Data JPA | 4.1.0 | Database ORM |
| H2 Database | (from parent) | In-memory database (dev) |
| Spring Kafka | (from parent) | Event streaming |
| JWT (jjwt) | 0.12.3 | Authentication tokens |
| Lombok | (from parent) | Code generation |
| Maven | 3.9.16 | Build tool (via wrapper) |
| Docker Compose | - | Local infrastructure orchestration |
| Apache Kafka | 7.6.0 (Docker) | Event broker (KRaft mode) |
| Elasticsearch | 8.16.1 (Docker) | Camunda data store |

**Infra versions (from <ref_file file="C:\vedant\account-onboarding-microservices\docker-compose.yaml" />):**
- Camunda: 8.9.0
- Confluent Kafka: 7.6.0
- Elasticsearch: 8.16.1

## Folder Structure

```
account-onboarding-microservices/
├── auth-service/ (8081)           # Auth & JWT
├── application-service/ (8082)    # Application persistence & offers
├── onboarding-service/ (8083)      # BPMN orchestration, Zeebe workers
├── document-service/ (8084)        # Document lifecycle & uploads
├── notification-service/ (8085)   # Scaffold (not implemented)
├── common-lib/                     # Shared DTOs, events, enums
├── frontend/ (63342)               # Static HTML/JS UI
├── docs/                           # Phase-by-phase implementation docs
├── pom.xml, mvnw*                  # Maven build
├── docker-compose.yaml            # Local infra
├── .env.example                    # Env template
├── README.md, ARCHITECTURE.md      # Documentation
```

**Key service packages:** `com.northbridge.<service>` (e.g., `com.northbridge.auth`)
**Resources:** BPMN/DMN/forms in `onboarding-service/src/main/resources/`

## Architecture

### Components & Communication

Event-driven architecture with 5 Spring Boot microservices:

1. **auth-service** (8081) - REST auth/JWT, no Kafka
2. **application-service** (8082) - Persists apps, produces `application.submitted`, consumes `offer.ready`, produces `offer.accepted`
3. **onboarding-service** (8083) - Orchestrator with Camunda Zeebe workers, consumes `application.submitted`/`offer.accepted`/`document.signed`, produces `offer.ready`/`document.requested`/`application.declined`/`account.activated`, executes DMN rules
4. **document-service** (8084) - Document lifecycle, consumes `document.requested`, produces `document.signed`
5. **notification-service** (8085) - Scaffold only. Email via Camunda HTTP connector in BPMN.

### Data Flow (Mermaid Diagram)

```mermaid
sequenceDiagram
    participant Customer
    participant Auth as auth-service (8081)
    participant App as application-service (8082)
    participant Kafka
    participant Onboard as onboarding-service (8083)
    participant Camunda as Camunda Zeebe
    participant Doc as document-service (8084)

    Customer->>Auth: Register/Login
    Auth-->>Customer: JWT Token

    Customer->>App: Submit Application (with JWT)
    App->>App: Persist Application
    App->>Kafka: application.submitted
    Kafka->>Onboard: application.submitted
    Onboard->>Camunda: Start BPMN Process

    Camunda->>Onboard: ValidateApplicationWorker
    Camunda->>Camunda: DMN Eligibility Check
    Camunda->>Onboard: PublishOfferWorker
    Onboard->>Kafka: offer.ready
    Kafka->>App: offer.ready
    App->>App: Persist Offer

    Customer->>App: View Offer
    Customer->>App: Accept Offer
    App->>Kafka: offer.accepted
    Kafka->>Onboard: offer.accepted
    Onboard->>Camunda: Correlate Message

    Camunda->>Onboard: PublishDocumentWorker
    Onboard->>Kafka: document.requested
    Kafka->>Doc: document.requested
    Doc->>Doc: Create Document Record

    Customer->>Doc: Upload Signed Document
    Doc->>Kafka: document.signed
    Kafka->>Onboard: document.signed
    Onboard->>Camunda: Correlate Message

    Camunda->>Camunda: Signing Ceremony (User Task)
    Camunda->>Camunda: Provisioning Approval (User Task)
    Camunda->>Onboard: ActivateAccountWorker
    Onboard->>Kafka: account.activated
    Onboard->>Onboard: Persist Account
```

### Kafka Topics

| Topic | Producer | Consumer |
|-------|----------|----------|
| application.submitted | application-service | onboarding-service |
| offer.ready | onboarding-service | application-service |
| offer.accepted | application-service | onboarding-service |
| document.requested | onboarding-service | document-service |
| document.signed | document-service | onboarding-service |
| application.declined | onboarding-service | (none - placeholder) |
| account.activated | onboarding-service | (none - placeholder) |

### BPMN Process

<ref_file file="C:\vedant\account-onboarding-microservices\onboarding-service\src\main\resources\bpmn\current-account-onboarding.bpmn" />

**Flow:** Start (application.submitted) → Validate → DMN Eligibility → Publish Offer → Wait Accept → Publish Document → Wait Signed → Signing Ceremony → Provisioning Approval → Activate/Decline

**Key elements:** Service tasks (ValidateApplication, PublishOffer, PublishDocument, ActivateAccount), Business Rule Task (DMN), Event-based gateways (timeout races), User tasks (human review). See ARCHITECTURE.md for full element list.

### DMN Decision

<ref_file file="C:\vedant\account-onboarding-microservices\onboarding-service\src\main\resources\dmn\validate-eligibility.dmn" />

**Inputs:** age, creditRating, annualIncome, yearsOfExperience
**Outputs:** eligibilityStatus, accountLimitTier, offeredLimit, declineReason

## Setup, Build, Run, Test, Lint

### Setup

**Prerequisites:**
- Java 21
- Docker (for local infrastructure)
- Maven 3.9.16 (included via wrapper)

**Local Infrastructure (Docker Compose):**
```bash
docker compose up -d
```
*Verified: Starts Camunda (ports 26500, 8080), Elasticsearch (9200), Kafka (9092), Kafka-UI (8085)*

### Build

**Clean compile (verified):**
```bash
./mvnw clean compile -DskipTests
```
*Verified: Build succeeds in ~1:47 min on Windows*

**Full build with tests:**
```bash
./mvnw clean install
```

**Package (create JARs):**
```bash
./mvnw clean package -DskipTests
```

### Run Services

**Run individual service (local profile):**
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local -pl <service-name>
```

Example:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local -pl onboarding-service
```

**Service ports (defaults):**
- auth-service: 8081
- application-service: 8082
- onboarding-service: 8083
- document-service: 8084
- notification-service: 8085
- frontend: 63342 (static files served by IDE or web server)

### Run with Camunda Cloud (SaaS)

1. Copy `.env.example` to `.env` and fill in Camunda credentials
2. Set `SPRING_PROFILES_ACTIVE=saas` and `PROCESS_DEPLOYER_ENABLED=true`
3. Run:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=saas -pl onboarding-service
```

### Deploy BPMN to Camunda

**Self-Managed (Local):**
1. Open Camunda Desktop Modeler
2. Set target to Camunda 8 Self-Managed
3. Use Cluster URL: `http://localhost:26500`
4. Click Deploy

**SaaS (Camunda Cloud):**
- Enable `PROCESS_DEPLOYER_ENABLED=true` in `application-saas.yml`
- BPMN/DMN/forms auto-deploy on service startup via ProcessDeployer

### Test

**Run all tests:**
```bash
./mvnw test
```

**Run specific service tests:**
```bash
./mvnw test -pl <service-name>
```

**Test coverage:**
- Currently minimal: only `AuthControllerIntegrationTest.java` exists in auth-service
- No linting configuration (checkstyle, spotbugs, PMD) found

### Lint

No automated linting configured. Manual code review recommended.

## Configuration

### Environment Variables

**Required for Camunda Cloud (SaaS):**
- `CAMUNDA_CLUSTER_ID` - Camunda cluster ID
- `CAMUNDA_REGION` - Camunda region (e.g., `sin-2`)
- `CAMUNDA_CLIENT_ID` - OAuth client ID
- `CAMUNDA_CLIENT_SECRET` - OAuth client secret

**Optional for local development:**
- `SPRING_PROFILES_ACTIVE` - `local` (default) or `saas`
- `PROCESS_DEPLOYER_ENABLED` - Enable auto BPMN deployment (default: false)
- `KAFKA_BOOTSTRAP_SERVERS` - Kafka address (default: `localhost:9092`)
- `SERVER_PORT_AUTH`, `SERVER_PORT_APPLICATION`, etc. - Service port overrides
- `AUTH_JWT_SECRET` - JWT signing secret (at least 32 chars)
- `AUTH_JWT_EXPIRATION_SECONDS` - Token expiration (default: 3600)
- `CORS_ALLOWED_ORIGINS` - Frontend origins (default: `http://localhost:63342`)

**See <ref_file file="C:\vedant\account-onboarding-microservices\.env.example" /> for full template.**

### Configuration Files

| File | Purpose |
|------|---------|
| `.env` | Local environment variables (gitignored) |
| `application-local.yml` | Local profile overrides (gitignored) |
| `application-saas.yml` | Camunda Cloud profile (onboarding-service) |
| `application.yml` | Default service configurations |
| `docker-compose.yaml` | Local infrastructure definition |

**Never commit secrets.** Use `.env` (gitignored) or secret managers for credentials.

## CI/CD and Deployment

**Status:** No CI/CD pipelines configured (no `.github/`, `Jenkinsfile`, or `.gitlab-ci.yml` found).

**Deployment modes:**
1. **Local Docker Compose** - Self-managed Camunda, Kafka, Elasticsearch
2. **Camunda Cloud (SaaS)** - Managed Camunda cluster with auto-deployment

**Infrastructure as Code:**
- Docker Compose only (`docker-compose.yaml`)
- No Terraform, CloudFormation, or Kubernetes manifests found

## Conventions

### Naming

- **Services:** `*-service` suffix (e.g., `auth-service`, `application-service`)
- **Packages:** `com.northbridge.<service-name>` (e.g., `com.northbridge.auth`)
- **Events:** `*Event` suffix in common-lib (e.g., `ApplicationSubmittedEvent`)
- **Entities:** Domain nouns (e.g., `Application`, `Offer`, `Document`)
- **Controllers:** `*Controller` suffix
- **Services:** `*Service` suffix
- **Workers:** `*Worker` suffix (Camunda workers)
- **Listeners:** `*Listener` suffix (Kafka consumers)

### Code Patterns

- **Layered architecture:** Controller → Service → Repository
- **Event-driven:** Services communicate via Kafka topics, not direct REST calls
- **Camunda workers:** Java classes annotated with `@JobWorker` handling BPMN service tasks
- **Kafka listeners:** `@KafkaListener` annotated methods consuming events
- **DTOs:** Shared via `common-lib` module
- **Exception handling:** Global `@RestControllerAdvice` classes

### Branching

**No branching convention documented.** Default appears to be single-branch (`main`/`master`).

### Commits

**No commit convention enforced.** No commitlint or pre-commit hooks found.

## Common Tasks

**Add Kafka event:** Event class in `common-lib/events/`, producer in service, `@KafkaListener` in consumer, update ARCHITECTURE.md.

**Add Camunda worker:** Class in `onboarding-service/workers/` with `@JobWorker(type="...")`, update BPMN in Modeler, deploy.

**Add service:** Module in root `pom.xml`, standard structure, depend on `common-lib`, configure port in `application.yml` and `.env.example`.

**Modify DMN:** Edit `validate-eligibility.dmn` in Camunda Modeler, redeploy via ProcessDeployer if enabled.

**Add REST endpoint:** Method in `*Controller` with `@GetMapping`/`@PostMapping`, add service logic, configure CORS if needed.

## Gotchas

**WSL networking:** If Spring Boot on Windows and Camunda in WSL Docker, set `ZEEBE_GATEWAY_ADDRESS` to WSL IP (`wsl hostname -I`), not localhost. See ARCHITECTURE.md:195-196.

**.env not auto-loaded:** Must export variables to environment before JVM start, or configure IDE. Camunda client auto-detects from env vars.

**Process deployer:** Keep `PROCESS_DEPLOYER_ENABLED=false` locally to avoid accidental deploys. Enable only in `application-saas.yml` or CI. See ARCHITECTURE.md:197.

**Notification service:** Scaffold only. Email via Camunda HTTP connector tasks in BPMN (Task_SendOfferEmail, etc.) to Mailtrap. See ARCHITECTURE.md:60-65.

**Unconsumed topics:** `application.declined` and `account.activated` have no consumers. Downstream handling not implemented. See ARCHITECTURE.md:181-182.

**Frontend ports:** JavaScript constants reference backend ports (8081-8084). Verify environment. See ARCHITECTURE.md:183.

**H2 database:** In-memory only, data lost on restart. No persistent DB config found. Consider MySQL/PostgreSQL for production.

**Maven warnings:** Unchecked operation warnings in some listeners (not critical). Use `-Xlint:unchecked` for details.

## Documentation Maintenance Rule

**When making changes to this codebase, agents MUST update this AGENTS.md file if they:**

1. Change the folder structure or add/remove services
2. Modify the tech stack (add/remove dependencies, change versions)
3. Alter the architecture (new Kafka topics, BPMN changes, service communication patterns)
4. Update build/run/test commands
5. Add or modify configuration files/variables
6. Set up CI/CD pipelines
7. Change conventions (naming, patterns, branching, commits)
8. Add new common tasks or gotchas

Update the relevant section with citations to the changed files. Keep the file under 16 KB; move lengthy details to `docs/` and link to them.
