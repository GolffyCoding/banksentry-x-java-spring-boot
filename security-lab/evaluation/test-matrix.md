# Verification matrix

Status describes this local code snapshot, not a production assurance statement.

| Category | Scope | Current status |
| --- | --- | --- |
| Unit | Security Lab synthetic scenario detection, honeypot evidence, unknown-scenario rejection | Automated JUnit coverage added; run `mvn test` in `backend/` |
| Unit | Risk calculations and response-policy evaluation | Not covered by automated tests yet |
| Integration | PostgreSQL migration and Lab persistence | Exercised by local compose startup and authenticated API smoke check; no repeatable integration test yet |
| Contract | Connector schema compatibility | Not covered |
| Security | Auth, BOLA, RBAC, SSRF, injection | Not covered by automated security tests |
| AI security | Prompt injection, tool abuse, RAG leakage | Lab fixtures only; no live model or RAG test |
| Transaction | Idempotency, concurrent writes, ledger integrity | Not covered |
| Detection | Precision, recall, F1, false negatives | Not benchmarked; precision requires reviewed labels, recall requires false-negative labels |
| Blockchain | Event parsing, reorg, duplicate event handling | Reorg is only represented by a synthetic Lab rule; not an integration test |
| Resilience | Provider/queue failure, retry, backpressure | Not covered |
| Performance | Throughput and latency under controlled load | Dashboard records runtime API and detection latency; no load benchmark has been run |
| DR | Backup, restore, failover | Not covered |
| UI | Role workflows and accessibility | Production build completed; no automated UI/accessibility suite |

The Security Lab tests evaluate structured synthetic fixtures only. They do not probe production services or establish that any control is effective outside the Lab.
