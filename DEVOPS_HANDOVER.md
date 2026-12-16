# DevOps handover for Northbridge onboarding

**Release status**  Source changes have been statically reviewed. The application still requires a build, tests, compatible persistent databases, working external services and an access review before customer traffic. No compute, broker, database or storage provider has been selected.

Start with the [minimum inputs per service](ENVIRONMENT_VARIABLES.md#minimum-settings-outside-local-development). The [template](.env.example) contains alternatives. Supply only the entries needed by a given process. The [migration report](CLOUD_MIGRATION_REPORT.md) lists file changes, release risks and decisions.

## Service inventory

| Module | Default HTTP port | Depends on | State owned |
|---|---:|---|---|
| Auth | 8081 | JDBC, shared signing key | Users, password hashes |
| Application | 8082 | JDBC, Auth HTTP, Kafka | Applications and offers |
| Onboarding | 8083 | JDBC, Kafka, remote Camunda 8 REST and gRPC | Accounts and declines |
| Document | 8084 | JDBC, Auth HTTP, Application HTTP, Kafka, shared directory | Metadata and signed files |
| Notification | 8085 | No active business integration | Scaffold only |

`common-lib` is a library. The existing frontend is static and separate. Port 63342 is the local browser origin. The existing local Kafka UI uses 8085, so use a different notification port locally if both must run.

### Service probes

| Request on each service port | 200 | 503 |
|---|---|---|
| `GET /health/live` | Spring reports correct liveness | Spring reports a broken process |
| `GET /health/ready` | Spring accepts traffic and applicable local checks succeed | Startup, draining, failed database check or inaccessible upload path |

The response bodies contain no details. The four stateful services acquire a pooled connection and call `isValid(2)`. Document also checks directory access. Notification only reports Spring availability. Allow for the pool acquisition timeout and validation time when configuring probes. Do not tie process restarts to an external dependency outage.

These probes do not verify Kafka delivery, job activation, connector execution, a functioning human task list, downstream authorization or the contents of storage. Check those separately. Application retains `GET /api/v1/applications/health` and Onboarding retains `GET /api/workflows/health` as simple HTTP checks.

### Connections to supply

- **JDBC** — Use a different logical database or isolated schema and least-privilege principal for each stateful service. Only H2 is bundled. The current source requires an already compatible schema outside `local`. There is no baseline migration or new JDBC driver. A different engine requires separate approval, driver work and schema testing. Validate TLS and timeouts for the selected JDBC driver. Allow for the total pool budget across replicas.
- **REST** — Application forwards the bearer token to Auth. Document forwards it to Auth and checks the application owner through Application’s offer endpoint. Document may look up the Auth profile if no signer name is supplied. Keep these endpoints private where appropriate. Check trusted certificates, allowed browser origins and the total latency of the nested calls.
- **Storage** — Give every Document instance the same readable, writable, persistent absolute directory. Pre-create it outside local development. Preserve existing path values in the metadata and workflow history or agree on an explicit data migration. A directory of files alone cannot reconstruct the metadata.
- **Kafka** — Provide reachable bootstrap and advertised broker addresses. Match [transport settings](ENVIRONMENT_VARIABLES.md#kafka-connectivity), trust chains, SASL mechanism or client certificates and [topic names](ENVIRONMENT_VARIABLES.md#kafka-topic-overrides) across the communicating services. The existing client libraries must support the chosen login module. Scope read, write and consumer group privileges to the table below.
- **Camunda** — Onboarding requires a remote Camunda 8 endpoint compatible with the pinned client. Supply both REST and gRPC addresses for self-managed, or SaaS cluster information and credentials. Verify the configured authentication method, certificate chain, clock synchronization, connection limits, credential cache and job permissions. Camunda's own database, search storage, active instances, identity and backups belong to the remote engine.
- **Connector** — The current BPMN uses three HTTP connector jobs directed to the Mailtrap sandbox. Confirm a connector runtime, the connector secret `MAILTRAP_API_TOKEN`, approved sender, inbox and permitted outbound access. An offer can be persisted while the process is still waiting for the email job. Do not send real customer data during a sandbox check.

## Topics and access

| Default topic | Write | Read | Default group |
|---|---|---|---|
| `application.submitted` | Application | Onboarding | `onboarding-service` |
| `offer.ready` | Onboarding | Application | `application-service` |
| `offer.accepted` | Application | Onboarding | `onboarding-service` |
| `document.requested` | Onboarding | Document | `document-service` |
| `document.signed` | Document | Onboarding | `onboarding-service` |
| `application.declined` | Onboarding | Onboarding | `onboarding-service` |
| `account.activated` | Onboarding | Onboarding | `onboarding-service` |

Keep the application ID as the event key. Ordering is per partition within a topic. Preserve partitioning, retained data, group IDs and committed offsets through the migration. A new group can replay from the beginning of retained data. Avoid running independent groups over the same business work. Watch consumer lag, skipped records, publish failures, uncertain starts and correlations.

## Workflow resources

Use the [current BPMN](onboarding-service/src/main/resources/bpmn/current-account-onboarding.bpmn), [DMN decision](onboarding-service/src/main/resources/dmn/validate-eligibility.dmn), [signing form](onboarding-service/src/main/resources/forms/signing-ceremony-form.form) and [provisioning form](onboarding-service/src/main/resources/forms/provisioning-approval-form.form). The `-initial.bpmn` file is historical. Keep process ID `current-account-onboarding` and decision ID `validateCurrentAccountApplication`.

Select one owner for resource deployment. If resources are managed separately, keep both `PROCESS_DEPLOYER_ENABLED` and `BPMN_DEPLOYMENT_ENABLED` false. The SDK switch defaults to true for SaaS. The custom deployer runs on application readiness only when explicitly enabled. Do not enable it on every replica. Verify the resource versions before allowing submissions. New instances start on the latest version. Keep workers compatible with instances already in flight.

## Manual validation checklist

Record the release identifier, service version, relevant configuration names, synthetic application ID, process instance key, topic partitions and offsets, test result and rollback owner. Keep credentials, payloads and signed files out of evidence logs.

### Before startup

- [ ] Build from the root Java 21 Maven project in your own environment. Include `common-lib`. Run the unit and integration tests and confirm executable packaging and startup for each intended service.
- [ ] Use an isolated test environment with synthetic data. Confirm destructive local schema creation is confined to disposable H2 memory databases. Check that nonlocal startup rejects missing database, JWT, broker, HTTP, Camunda and storage settings. Verify an explicit unencrypted protocol is never selected accidentally.
- [ ] Review access for the account and status APIs, Kafka test endpoint, manual process start, admin helpers, any console, document downloads and the two health paths. Resolve the browser URLs, signing form link and connector destination described in the report before a remote UI trial.
- [ ] Verify backups and restore procedures for databases, uploaded files, Kafka state and the remote workflow engine. Capture in-memory records before shutting down a source JVM if they matter.

### Happy path

1. [ ] Check readiness on each service. Register a synthetic user with `POST /api/auth/register` and log in with `POST /api/auth/login`. Verify `GET /api/auth/validate` and `GET /api/auth/me` using the bearer token. Confirm a different auth replica accepts the same token.
2. [ ] Send `POST /api/v1/applications/submit` with that token and a unique ID. Use a new ID for every run. An example for the high tier of the existing DMN follows.

```json
{
  "applicationId": "SYNTHETIC-UNIQUE-ID",
  "applicantName": "Test Customer",
  "email": "customer@example.test",
  "payload": {
    "personalDetails": { "dob": "1990-01-01" },
    "employmentDetails": {
      "annualIncome": 700000,
      "creditRating": "Good",
      "yearsOfExperience": 6
    }
  }
}
```

3. [ ] Expect HTTP 202. Check `GET /api/v1/applications/my-application`, one submitted event, one new process, an approved decision, a pending offer of 100000, and completion of the offer email job. The application row reports submission. Use Onboarding for the final outcome.
4. [ ] Retrieve `GET /api/offers/{applicationId}`, then `POST /api/offers/{applicationId}/accept`. Verify `offer.accepted` correlates to `OfferAccepted` by application ID and produces one document request. A second acceptance of the same offer should return 409.
5. [ ] Retrieve `GET /api/documents/{applicationId}`. Confirm upload before signature is rejected. Call `POST /api/documents/{applicationId}/sign`, then `POST /api/documents/{applicationId}/upload` with a synthetic multipart field named `file`. Verify `PENDING → SIGNED → UPLOADED` and a single `document.signed` event after upload.
6. [ ] Download `GET /api/documents/{applicationId}/file` through another replica with the owner's token and compare file bytes. Confirm another customer's token cannot read, sign or upload that document.
7. [ ] Verify `DocumentSigned` correlation. Complete the document review and provisioning tasks in Camunda with `signingDecision` and `provisioningDecision` set to `APPROVED`. Check one account, `account.activated`, the activation email job, `GET /api/accounts/{applicationId}` and `GET /api/applications/{applicationId}/status` with `overallStatus=ACTIVATED`.

### Negative cases, restart and recovery

- [ ] Exercise the standard tier and a `Bad` credit rating. Check `DECLINED`, decline reason, decline email and absence of an account for rejected applications. Test both human rejections and the model’s offer, document and approval timeout branches.
- [ ] Check missing, expired and invalid tokens. Verify ownership across customers, document path restrictions and controlled 503 responses for unavailable downstream HTTP services.
- [ ] In isolation, interrupt broker and Camunda connectivity and restore it. Inspect acknowledgement failures, group recovery, retry exhaustion, alerts and possible missed or duplicate events. Verify one account per approved application after job redelivery.
- [ ] Confirm shutdown stops new requests, consumers drain, workers close through the SDK and unfinished jobs can resume. Check that data survives JVM replacement and that readiness returns after restoration. Measure shutdown with load before choosing a termination budget.
- [ ] Confirm console logs contain no credentials, applicant data, document contents or raw event bodies. Record actual startup, latency, lag and error thresholds from the test environment.

### Cutover and rollback

Pause intake if reconciliation shows missing or duplicated work. Compare application IDs, account rows, document checksums, offsets and active workflow keys before resuming. For an uncertain workflow start, check Camunda first. For an uncertain message, inspect the active subscription and process state. Avoid blind retries or offset resets. Return to a previously verified compatible application release if needed and preserve writes made since cutover. Reconcile messages and external effects separately from any database restore.
