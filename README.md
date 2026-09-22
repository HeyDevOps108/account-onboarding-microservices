Overview

This repo supports two Camunda deployment modes:

- Self-managed (local Docker/WSL) — runs Camunda (Operate/Zeebe) locally via docker-compose.
- Camunda Cloud (C8 SaaS) — uses Camunda's managed cluster and OIDC/Client credentials.

Quick start — Self-managed (local)

1. Start local infra (in WSL):
   cd /path/to/repo
   docker compose up -d

2. Get WSL IP from PowerShell and start onboarding service (PowerShell):
   $wslIp = (wsl hostname -I).Trim().Split(' ')[0]
   $env:ZEEBE_GATEWAY_ADDRESS = "$wslIp:26500"
   $env:SPRING_PROFILES_ACTIVE = 'local'
   .\mvnw.cmd -f onboarding-service\pom.xml -DskipTests spring-boot:run

3. Manual BPMN deploy (if auto-deployer disabled):
   Use the BPMNDeploymentTool in onboarding-service util or using desktop modeler (Cluster URL http://localhost:26500, Operate URL http://localhost:8080/operate, tasklist URL http://localhost:8080/tasklist username: <username>, password: <password>).

Quick start — Camunda Cloud (C8 SaaS)

1. Copy .env.example -> .env and fill the CAMUNDA_* values (do NOT commit .env).
   Set:
     SPRING_PROFILES_ACTIVE=saas
     PROCESS_DEPLOYER_ENABLED=true
     CAMUNDA_CLUSTER_ID=<cluster-id>
     CAMUNDA_REGION=<region>
     CAMUNDA_CLIENT_ID=<client-id>
     CAMUNDA_CLIENT_SECRET=<client-secret>

2. Start the service (PowerShell):
   $env:SPRING_PROFILES_ACTIVE = 'saas'
   .\mvnw.cmd -f onboarding-service\pom.xml -DskipTests spring-boot:run

Files to keep in git

- onboarding-service/src/main/resources/application-local.yml (example for self-managed)
- onboarding-service/src/main/resources/application-saas.yml (example for Camunda Cloud)
- .env.example (placeholders only)
- src/main/resources/bpmn/* (BPMN resources)
- docs/ (deployment and BPMN instructions)

Caution

- If no active profile is set, presence of CAMUNDA_* environment variables will trigger a Camunda Cloud (SaaS) deploy on startup. To avoid accidental cloud deployment when running locally, set SPRING_PROFILES_ACTIVE=local or remove/comment CAMUNDA_* env vars.

Security

- Never commit .env with secrets. Use .env (gitignored) or your CI secret manager.

If you want, add CI deployment notes or a scripts/ folder to automate environment setup.  