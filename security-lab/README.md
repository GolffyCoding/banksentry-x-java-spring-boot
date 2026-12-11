# Security Lab (synthetic only)

This scaffold documents the isolated test scope. The current application stores run records in the `security_lab` PostgreSQL schema and generates deterministic synthetic outcomes; it does not execute attacks, open network connections, call an AI provider, or use production connectors.

The PostgreSQL schema is logically separated from production events, but it is in the same database and deployment. It is not a production-grade network-isolated lab. Do not add a runnable vulnerable service or point scenarios at real systems without an approved, isolated lab deployment and verified scope.

Red-agent runs must use synthetic fixtures or explicitly approved resources. Record scope, operator, run time, expected evidence, observed detection, containment, and cleanup for every future executable scenario. Validate tenant boundaries and ensure lab records are never consumed by production detection or response.
