# Dellivery NDR Rescue: design

## Status (23 Dec 2026)
- **Done:** Spring Boot skeleton with health check, local Postgres, manual sandbox probes.
- **Check:** `V1__init.sql` applied and four tables present.
- **Not built:** TMS client, agent, eval hooks, chat UI, ops console, deployment.

## Principle
The LLM interprets; code decides. The model never calls the TMS.

## Flow
    TMS poll + webhook -> ingest (dedupe)
    Chat UI + eval hooks -> orchestrator (state machine) <-> LLM (extraction)
    orchestrator -> Postgres (state, outbox, timeline)
    outbox -> TMS client (rate limit, retry, verify) -> TMS
    ops console -> Postgres

## Stack
Java 21, Spring Boot, Postgres, Flyway, JdbcClient, RestClient, React (Vite), Gemini Flash-Lite, JUnit 5, WireMock.
No Kafka, Redis, n8n or vector database.

## Packages (`com.dellivery.ndr`)
`tms`, `conversation`, `llm`, `api`, `ops`, `config`

## States
| From | Event | To |
|---|---|---|
| COLLECTING | details valid | CONFIRMING |
| CONFIRMING | yes | WRITING |
| CONFIRMING | change | COLLECTING |
| WRITING | TMS matches request | RESOLVED |
| WRITING | mismatch or retries used up | HUMAN |
| any | STOP | OPTED_OUT |
| any | abuse | CLOSED |
| COLLECTING | no reply after one reminder | HUMAN |

## Data
`conversations`, `messages`, `outbox`, `timeline` (see `V1__init.sql`).

## TMS write rules
1. One idempotency key per confirmed decision (conversation ID + decision number).
2. Save key and payload in `outbox` before sending.
3. On timeout or 5xx, retry with the same key and body.
4. On 429, wait for `Retry-After`.
5. If still unknown, read the shipment timeline; an action ID in `note` identifies our re-attempt.
6. Tell the customer it is done only when the TMS state matches the request.

## Sandbox findings
- Same key and same body sent twice: one `REATTEMPT_SCHEDULED` entry.
- Same key with a different slot: success-style reply, slot unchanged.
- A write reply has status, next attempt, address, payment mode and opt-out, but no timeline.
- `GET /v1/shipments/{awb}` has the timeline; `note` appears in the entry's `detail`.

Not yet tested: 5xx and 429 bodies, other write endpoints, pincode check, webhook.

## Run locally
    docker compose up -d
    .\mvnw.cmd spring-boot:run

Health: http://localhost:8080/actuator/health. Database port: 5433.
Keys go in environment variables, never in Git.