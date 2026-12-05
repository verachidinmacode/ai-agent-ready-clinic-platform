# Clinic agent platform

A local reference application for patient-scoped clinic tools, a LangGraph client, and staff-reviewed appointment requests. The MCP endpoint implements a small stateless subset of the 2025-11-25 JSON-RPC protocol over HTTP. It is an educational prototype, not a clinical system. Do not use real patient information.

## Prerequisites

Java 21+, Maven 3.9+, Docker with Compose, Python 3.10+, and access to Maven Central, Docker Hub, and PyPI. This environment did not have Maven or Docker and could not resolve Maven Central, so the Java application and dependency-backed agent could not be executed here.

## Run locally

```sh
docker compose up -d
mvn spring-boot:run
```

In a second terminal:

```sh
python3 -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
python agent.py available_slots --user alice
python agent.py clinic_faq --topic hours --user alice
python agent.py request_appointment --slot-id 1 --user alice
python agent.py my_appointments --user alice
```

Enter `alice-demo` at the password prompt. `bob` / `bob-demo` is a second patient. Slots are seeded for 2030; adjust `schema.sql` if they are in the past when trying the demo. The client is a deterministic, one-node LangGraph example: it does not use a language model or parse free text. For free-form questions, an AI client can choose among the published MCP tools; the FAQ itself only returns vetted demo text.

Staff review uses a separate identity and interface. Inspect the queue and substitute a request ID returned above:

```sh
curl -u reviewer:reviewer-demo http://127.0.0.1:8080/staff/requests
curl -u reviewer:reviewer-demo -X POST http://127.0.0.1:8080/staff/requests/REQUEST_ID/approve
# Or replace approve with reject.
```

After approval, the patient can see the status through `my_appointments`. A slot is booked only when the approval succeeds; if it has already been booked, the request becomes `UNAVAILABLE`. The SQL conditional update prevents two reviewers from booking the same slot. Pending requests do not reserve slots.

## MCP example

The MCP endpoint is `http://127.0.0.1:8080/mcp` with HTTP Basic authentication for this local demonstration. Use a patient account, not the staff account. The server responds to `initialize`, `ping`, `tools/list`, and `tools/call`; notifications are accepted without a response body. Example:

```sh
curl -u alice:alice-demo http://127.0.0.1:8080/mcp \
  -H 'Content-Type: application/json' -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"my_appointments","arguments":{}}}'
```

The endpoint is a minimal protocol implementation, not a full MCP SDK or a certified interoperable server. It does not implement SSE streams, discovery, OAuth, protocol negotiation, origin validation, or all protocol error cases. See [ARCHITECTURE.md](ARCHITECTURE.md) for boundaries and the implementation plan.

## Security boundaries and limitations

* Patient queries derive the patient identifier from the authenticated principal; no tool accepts a patient ID. Staff endpoints require a separate staff role. Basic authentication and hardcoded passwords are strictly local demo mechanisms.
* Each well-formed `tools/call` writes an attempt before execution. Successful operations and validation failures also write an outcome without arguments, FAQ text, or patient records. An unavailable audit database prevents the call from executing. Malformed requests, failed authentication, infrastructure failures, and unhandled exceptions do not all have a corresponding outcome; deployment needs gateway/security-event logging and alerting. Database administrators can alter audit rows: this is not tamper-evident storage.
* Human confirmation is represented by a staff-only API call, not proof that a human performed it. A real deployment must use staff identity, MFA, an interactive review UI and policies that keep staff credentials unavailable to agents. The demo has no CSRF protection and must only be bound to loopback.
* There is no patient registration, model, EHR integration, accessibility-tested UI, medical advice, consent management, production identity provider, encryption configuration, or regulatory assessment. Do not expose this service to a network or put real patient data in it.
