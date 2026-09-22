# Event-Driven Account Onboarding Platform

A modern, event-driven microservices architecture designed to handle the end-to-end lifecycle of current-account onboarding. 

This platform uses **Spring Boot** microservices communicating asynchronously via **Apache Kafka**, with stateful workflow orchestration and human-task management handled by **Camunda 8 (Zeebe)**.

## 🚀 Tech Stack
* **Backend:** Java 21, Spring Boot 3, Spring Data JPA
* **Orchestration & Rules:** Camunda 8 (Zeebe), BPMN 2.0, DMN (Decision Model and Notation), FEEL
* **Event Streaming:** Apache Kafka
* **Database:** H2 (In-Memory) / MySQL ready
* **Infrastructure:** Docker, Docker Compose, Windows Subsystem for Linux (WSL)

## 🏗️ Architecture Overview

The system is broken down into domain-specific microservices to ensure loose coupling. Instead of synchronous REST calls, the services react to domain events (e.g., `application.submitted`, `offer.accepted`) via Kafka.

1. **Auth Service:** Manages customer authentication and issues JWTs.
2. **Application Service:** Handles the persistence of user applications and generates offers.
3. **Document Service:** Manages document lifecycles, file uploads, and digital signing confirmations.
4. **Onboarding Service:** The central orchestrator. It hosts the Camunda Zeebe workers, correlates Kafka messages to BPMN processes, and executes DMN business rules to determine account eligibility.
5. **Notification Service:** Handles automated email delivery for approvals and declines (via Mailtrap).

> **Note:** For a complete breakdown of Kafka topic producers/consumers and the exact BPMN orchestration flow, please see the [ARCHITECTURE.md](./ARCHITECTURE.md) file.

## ⚙️ Running the Project Locally

The project supports two deployment modes for the Camunda engine: **Self-Managed (Local Docker)** and **Camunda Cloud (SaaS)**. 

### Option 1: Self-Managed (Local via Docker Compose)
This is the recommended approach for local development.

1. **Start the local infrastructure:**
   Ensure Docker is running, then spin up Kafka, Zeebe, Operate, and Tasklist.
   ```bash
   docker compose up -d
Start the Spring Boot services:
Set the active profile to local to ensure the application connects to your local containers instead of the cloud.

Bash
# Example for running the onboarding-service
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
(If running via WSL, ensure ZEEBE_GATEWAY_ADDRESS is pointing to your WSL IP address).

Deploy the BPMN Workflow:
Open the Camunda Desktop Modeler, set the target to Camunda 8 Self-Managed, use http://localhost:26500 for the Cluster URL, and click Deploy.

### Option 2: Camunda Cloud (SaaS)
If you prefer to use Camunda's managed cloud cluster:

Copy .env.example to .env and fill in your cloud credentials:

Code snippet
SPRING_PROFILES_ACTIVE=saas
PROCESS_DEPLOYER_ENABLED=true
CAMUNDA_CLUSTER_ID=<cluster-id>
CAMUNDA_REGION=<region>
CAMUNDA_CLIENT_ID=<client-id>
CAMUNDA_CLIENT_SECRET=<client-secret>
Start the service. The Spring SDK will automatically detect the credentials and deploy your local .bpmn and .dmn files to the cloud.

Bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=saas
🔒 Security & Best Practices
Credentials: No secrets, .env files, or IDE configurations (.idea/) are checked into this repository.

Maven Wrapper: The repository includes mvnw to ensure consistent, portable builds across all environments without requiring a local Maven installation.