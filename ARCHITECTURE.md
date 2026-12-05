# Architecture and implementation plan

## Goal and flow

A patient-authenticated assistant can list available slots, read its own requests, retrieve narrow clinic FAQs, and propose an appointment. Staff separately review proposals. Approval is the only path that books a slot; denial or a slot conflict never books it.

```mermaid
flowchart LR
  P[Patient] --> G[LangGraph client or MCP client]
  G -->|patient identity| M[Spring Security + MCP endpoint]
  M --> S[Clinic service]
  S --> DB[(PostgreSQL)]
  H[Staff reviewer] -->|staff identity| R[Review API]
  R --> S
  S --> A[Audit events in PostgreSQL]
```

## Trust and data boundaries

Spring Security assigns demo patient and staff roles. The service uses the patient principal in the ownership predicate for `my_appointments` and when creating a request; callers cannot supply another patient ID. Staff see the review queue by design. FAQ answers are static, non-diagnostic text. MCP tools have no approval or rejection capability. The review API records the reviewer and decision, and transactionally changes a still-free future slot and request state. Audit attempts are committed before agent operations; operation outcomes are committed with successful mutations. Audit events contain actor, action, outcome, timestamp and optional request ID, not tool arguments.

The implementation is a reference baseline, not a production security guarantee: static demo credentials, no MFA, no tenant model, no row-level security, no tamper-resistant audit, no application-level rate limits, no TLS, and incomplete security-event logging. A clinician must curate any real FAQ, and production should restrict model output to safe, sourced content and provide an escalation path. Never put real PHI in this demo.

## Current components

- Java 21, Spring Boot, Spring Security and JDBC with PostgreSQL persistence.
- Minimal stateless MCP JSON-RPC HTTP adapter for tool discovery and calls.
- A Python LangGraph client with one deterministic tool node. It demonstrates orchestration, not autonomous reasoning or a full conversational agent. No LLM or persistent graph checkpoint is configured.
- Staff-only queue and decision endpoints; immutable slot booking is protected by an atomic conditional update.
- Database-backed audit attempts and outcomes for well-formed tool calls.

## Implementation plan

1. **Prove the baseline:** run with PostgreSQL; add integration tests for cross-patient access, patient-versus-staff authorization, audit persistence, approval/rejection, and concurrent booking. Exercise the endpoint against an official MCP client and conformance suite. Establish migrations and continuous integration.
2. **Identity and review:** replace demo Basic auth with a standards-based identity provider, short-lived audience-bound tokens, patient-to-subject mapping, staff MFA and an accessible interactive reviewer UI. Keep reviewer credentials out of agent processes. Implement CSRF protection, TLS, origin validation, strict request validation, rate limits, least-privilege database roles, and secret management.
3. **Reliable audit:** capture rejected authentication, malformed calls, failures and decision attempts at the appropriate boundary; correlate requests without recording unnecessary patient data. Move audit events to append-only, access-controlled, tamper-evident storage with retention, monitoring and alerting. Define behavior for outages.
4. **Agent and clinical controls:** integrate a model provider through an actual LangGraph decision graph with durable checkpoints, strict tool schemas, scoped credentials, prompt-injection defenses and bounded execution. Route clinical questions to qualified staff and ground non-clinical answers in approved, versioned content. Do not allow model output or patient-provided text to grant authorization or approve actions.
5. **Operations and assurance:** add database migrations, backups and recovery drills, observability with PHI redaction, consent and data lifecycle controls, threat modeling, security testing, load testing, privacy assessment and applicable legal/compliance review. Integrate real scheduling/EHR systems only with verified identity mapping and idempotent, auditable transactions.
