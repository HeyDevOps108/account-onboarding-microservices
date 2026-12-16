# Application environment variables

Start with the table below. Each row describes **one JVM**. Give each stateful service its own database credentials. Use the same topic names at both ends of an event.

The [placeholder template](.env.example) lists alternative settings together for reference. Fill only the applicable keys and omit the others. Never load the entire template unchanged. Use the process environment or an equivalent Spring configuration source. A literal empty value can override a working default.

## Minimum settings outside local development

| Service | Required inputs | Additional conditions |
|---|---|---|
| Auth | Database, `AUTH_JWT_SECRET` | All replicas must share the key. |
| Application | Database, Kafka, `AUTH_SERVICE_URL` | Match the Kafka security branch below. |
| Onboarding | Database, Kafka, one Camunda connection mode | Includes account and decline persistence. |
| Document | Database, Kafka, `AUTH_SERVICE_URL`, `APPLICATION_SERVICE_URL`, `DOCUMENT_UPLOAD_DIR` | The shared directory must already exist. |
| Notification | None | This scaffold has probes only. It does not deliver workflow emails. |

**Database** means `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. **Kafka** means `KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_SECURITY_PROTOCOL` and any credentials or trust material required by that protocol. **Four APIs** means every service except Notification. **Kafka clients** means Application, Onboarding and Document.

For self-managed Camunda supply both endpoint URIs, the authentication method and its credentials. For the SaaS profile supply the cluster ID, region, client ID and client secret. The SDK derives the SaaS endpoint addresses.

## Profiles and precedence

| Active profiles | Database and service defaults | Workflow client |
|---|---|---|
| None or a nonlocal profile such as `production` | External configuration, schema validation, H2 consoles disabled | Self-managed with explicit addresses and auth method |
| `local` | In-memory H2 and local connection defaults | Self-managed with local endpoints |
| `saas` | External database and Kafka settings still required | Camunda SaaS with OIDC |
| `local,saas` | Local database and Kafka defaults | Remote SaaS credentials required |
| `local,wsl` | Local defaults with optional Windows broker detection | Configure Camunda addresses separately if needed |

- Select `local` explicitly for development. Never include it in a deployed profile list. The schema guard limits local automatic recreation to in-memory H2. With any persistent database use pre-existing tables and leave schema mutation disabled.
- Only onboarding in the `local` profile imports optional `../.env` and `.env` as Spring properties files. Select the profile before startup. Other services require exported values or equivalent Spring configuration.
- Prefer one name per setting. Direct Spring environment property overrides take precedence over YAML fallbacks. The inventory lists application-facing names and selected standard overrides. It does not enumerate every property of Spring or the JVM.
- Use absolute HTTP(S) base addresses without user information, query strings or fragments. Use trusted HTTPS endpoints for credentials and authenticated traffic. For Kafka use broker addresses without URL schemes.

## Environment and process

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | All | Optional. With no profile, external settings are required. See the profile table. |
| `SERVER_PORT` | All | Optional. Standard Spring override for one process. It takes precedence over the service fallback below. |
| `SERVER_PORT_AUTH` | Auth | Optional. Default `8081`. |
| `SERVER_PORT_APPLICATION` | Application | Optional. Default `8082`. |
| `SERVER_PORT_ONBOARDING` | Onboarding | Optional. Default `8083`. |
| `SERVER_PORT_DOCUMENT` | Document | Optional. Default `8084`. |
| `SERVER_PORT_NOTIFICATION` | Notification | Optional. Default `8085`. The existing local Kafka UI also uses this port. |
| `SHUTDOWN_TIMEOUT` | All | Optional. Default `45s` per Spring lifecycle phase. Kafka listener containers use this budget for shutdown too. |
| `LOG_LEVEL` | All | Optional. Default `INFO` to the console. Keep sensitive environments out of verbose framework logging. |
| `CORS_ALLOWED_ORIGINS` | Four APIs | Optional. No cross-origin browser access by default. Local allows `http://localhost:63342`. Use explicit HTTP(S) origins, including ports where applicable. |

## Database

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `DB_URL` | Four APIs | Required outside local. Use a JDBC URL for a pre-existing schema and the driver on the classpath. Keep credentials separate. |
| `DB_USERNAME` | Four APIs | Required for persistent storage. Use a separate principal for each service. |
| `DB_PASSWORD` | Four APIs | Required for persistent storage. Secret. Local embedded H2 alone allows a blank password. |
| `DB_POOL_MAX_SIZE` | Four APIs | Optional. Default `10` per instance. Include all replicas when sizing the database. |
| `DB_POOL_MIN_IDLE` | Four APIs | Optional. Default `1`. Keep at or below the maximum pool size. |
| `DB_CONNECTION_TIMEOUT_MS` | Four APIs | Optional. Default `10000` ms for pool acquisition. Configure driver and network timeouts separately where needed. |
| `DB_VALIDATION_TIMEOUT_MS` | Four APIs | Optional. Default `3000` ms. Keep below the acquisition timeout. |
| `DB_MAX_LIFETIME_MS` | Four APIs | Optional. Default `1800000` ms. Coordinate with server and network connection lifetimes. |

## Identity, downstream HTTP and documents

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `AUTH_JWT_SECRET` | Auth | Required outside local. Secret with at least 32 UTF-8 bytes. Share across auth replicas. If omitted locally a temporary key is generated per process. |
| `AUTH_JWT_EXPIRATION` | Auth | Optional. Default `86400000` ms. Must be positive. This is also the unit of `expiresIn`. |
| `AUTH_SERVICE_URL` | Application, Document | Required outside local. Local default `http://localhost:8081`. Clients append `/api/auth/validate` and Document also uses `/api/auth/me`. |
| `APPLICATION_SERVICE_URL` | Document | Required outside local. Local default `http://localhost:8082`. Ownership check appends `/api/offers/{applicationId}`. |
| `HTTP_CONNECT_TIMEOUT_MS` | Application, Document | Optional. Positive integer. Default `3000` ms. |
| `HTTP_READ_TIMEOUT_MS` | Application, Document | Optional. Positive integer. Default `10000` ms per call. No application retry loop. |
| `DOCUMENT_UPLOAD_DIR` | Document | Required outside local. Existing readable and writable directory at the same absolute path on every instance. Local creates `uploads` relative to the working directory. |

## Kafka connectivity

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka clients | Required outside local unless the Spring override is set. Comma-separated `host:port` entries. Local default `localhost:9092`. |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Kafka clients | Optional alternative. As a process environment variable it overrides the application YAML. Set only one broker setting. |
| `KAFKA_CONSUMER_GROUP_ID` | Kafka clients | Optional. Defaults to the service name. Preserve each current group and share that group only among replicas of the same service. |
| `KAFKA_SECURITY_PROTOCOL` | Kafka clients | Required outside local. `SSL`, `SASL_SSL`, `SASL_PLAINTEXT` or `PLAINTEXT`. Local default `PLAINTEXT`. Select an encrypted protocol for sensitive traffic. |
| `KAFKA_SASL_MECHANISM` | Kafka clients | Required for either SASL protocol. The mechanism must be available in the installed client. |
| `KAFKA_SASL_JAAS_CONFIG` | Kafka clients | Required for SASL unless a JVM JAAS file is configured through `java.security.auth.login.config`. Secret. Supply the complete login-module configuration. |
| `KAFKA_SSL_TRUSTSTORE_LOCATION` | Kafka clients | Optional with TLS. Use for custom trust roots. Otherwise the JVM trust configuration applies. |
| `KAFKA_SSL_TRUSTSTORE_TYPE` | Kafka clients | Optional with a truststore location. Set to match the file format. |
| `KAFKA_SSL_TRUSTSTORE_PASSWORD` | Kafka clients | Conditional with a configured truststore. Secret. Supply when required by the store. |
| `KAFKA_SSL_KEYSTORE_LOCATION` | Kafka clients | Required for file-based client certificates when the broker requires mutual TLS. |
| `KAFKA_SSL_KEYSTORE_TYPE` | Kafka clients | Optional with a keystore location. Set to match the file format. |
| `KAFKA_SSL_KEYSTORE_PASSWORD` | Kafka clients | Required with a configured client keystore. Secret. |
| `KAFKA_SSL_KEY_PASSWORD` | Kafka clients | Conditional with a configured keystore. Secret. Supply the private key password when needed. |

## Kafka topic overrides

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `KAFKA_TOPIC_APPLICATION_SUBMITTED` | Application → Onboarding | Optional. Default `application.submitted`. |
| `KAFKA_TOPIC_OFFER_READY` | Onboarding → Application | Optional. Default `offer.ready`. |
| `KAFKA_TOPIC_OFFER_ACCEPTED` | Application → Onboarding | Optional. Default `offer.accepted`. |
| `KAFKA_TOPIC_DOCUMENT_REQUESTED` | Onboarding → Document | Optional. Default `document.requested`. |
| `KAFKA_TOPIC_DOCUMENT_SIGNED` | Document → Onboarding | Optional. Default `document.signed`. |
| `KAFKA_TOPIC_APPLICATION_DECLINED` | Onboarding → Onboarding | Optional. Default `application.declined`. |
| `KAFKA_TOPIC_ACCOUNT_ACTIVATED` | Onboarding → Onboarding | Optional. Default `account.activated`. |

## Camunda remote engine

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `CAMUNDA_GRPC_ADDRESS` | Self-managed | Required outside local. Include `http://` or `https://` and the gateway port. Local default `http://localhost:26500`. |
| `CAMUNDA_REST_ADDRESS` | Self-managed | Required outside local. Local default `http://localhost:8080`. |
| `CAMUNDA_AUTH_METHOD` | Self-managed | Required outside local. Select `basic`, `oidc` or explicit `none` only for an unauthenticated engine. Local default `none`. |
| `CAMUNDA_USERNAME` | Self-managed | Required with `basic`. |
| `CAMUNDA_PASSWORD` | Self-managed | Required with `basic`. Secret. |
| `CAMUNDA_TOKEN_URL` | Self-managed | Required with `oidc`. Provide the absolute token endpoint so the SDK does not use local discovery. |
| `CAMUNDA_AUDIENCE` | Self-managed | Required with `oidc`. Use the audience accepted by the engine. |
| `CAMUNDA_CLIENT_ID` | OIDC and SaaS | Required for self-managed `oidc` and for `saas`. |
| `CAMUNDA_CLIENT_SECRET` | OIDC and SaaS | Required for self-managed `oidc` and for `saas`. Secret. |
| `CAMUNDA_CLUSTER_ID` | SaaS | Required for `saas`, including `local,saas`. |
| `CAMUNDA_REGION` | SaaS | Required for `saas`. Use the Camunda cluster region. |
| `CAMUNDA_REQUEST_TIMEOUT` | Onboarding | Optional. Default `10s` for Camunda client requests. |
| `CAMUNDA_MAX_JOBS_ACTIVE` | Onboarding | Optional. Default `32` per worker. Account for every worker and replica. |
| `CAMUNDA_JOB_TIMEOUT` | Onboarding | Optional. Default `5m`. Size above processing, Kafka acknowledgement and job completion times. |
| `CAMUNDA_CLIENT_CACERTIFICATEPATH` | Onboarding | Optional Spring binding of `camunda.client.ca-certificate-path` for a custom engine CA. Verify the required REST and gRPC trust chains. |
| `CAMUNDA_CLIENT_AUTH_CREDENTIALSCACHEPATH` | OIDC and SaaS | Optional Spring binding of `camunda.client.auth.credentials-cache-path`. SDK default is under the process home in `.camunda/credentials`. Protect cache permissions and verify writability. |

## Camunda resources and restricted controls

| Variable | Applies to | Requirement and behavior |
|---|---|---|
| `PROCESS_DEPLOYER_ENABLED` | Onboarding | Optional. Default `false`. Only explicit `true` enables the application’s startup deployment of model resources. A requested deployment failure stops startup. |
| `BPMN_DEPLOYMENT_ENABLED` | Onboarding | Optional. SDK deployment switch, default `false` for self-managed and `true` for `saas`. Independent of the custom deployer. |
| `BPMN_RESOURCE_PATH` | Onboarding | Optional. Default `/bpmn/current-account-onboarding.bpmn`. Used by the custom deployer. |
| `DMN_RESOURCE_PATHS` | Onboarding | Optional. Default `/dmn/validate-eligibility.dmn`. |
| `FORMS_RESOURCE_PATHS` | Onboarding | Optional. Defaults to `/forms/signing-ceremony-form.form,/forms/provisioning-approval-form.form`. |
| `PROCESS_START_API_ENABLED` | Onboarding | Optional. Default `false`. Leave the manual workflow endpoint disabled in deployed environments. |
| `ONBOARDING_ADMIN_ENABLED` | Onboarding | Optional. Default `false`. Leave the development account creation endpoint disabled. |

## Configuration outside these JVMs

The existing Camunda HTTP connector resolves `MAILTRAP_API_TOKEN` in its own secret store. It also needs the sandbox endpoint and sender in the model to be valid. A Java environment variable alone does not configure that secret. The browser and Camunda signing form contain fixed local addresses. See the [migration report](CLOUD_MIGRATION_REPORT.md) before enabling customer traffic.

## Migration from the previous example

- The application reads `AUTH_JWT_EXPIRATION` in milliseconds. The previous template's `AUTH_JWT_EXPIRATION_SECONDS` was unused. Use `CORS_ALLOWED_ORIGINS` in place of the unused `APP_CORS_ALLOWED_ORIGINS`.
- `ONBOARDING_SERVICE_URL`, `KAFKA_PORT` and `FRONTEND_PORT` do not configure these Java service clients. The workflow starts through Kafka. Use the actual endpoint and broker settings above.
- The local-only service name, broker and endpoint defaults are defined in the application YAML. The worker and listener bindings use [KafkaClientSettings](common-lib/src/main/java/com/northbridge/common/config/KafkaClientSettings.java) and the service-specific topic entries.
- See [Auth](auth-service/src/main/resources/application.yml), [Application](application-service/src/main/resources/application.yml), [Onboarding](onboarding-service/src/main/resources/application.yml), [SaaS](onboarding-service/src/main/resources/application-saas.yml), [Document](document-service/src/main/resources/application.yml) and [Notification](notification-service/src/main/resources/application.yml) for configuration sources.
