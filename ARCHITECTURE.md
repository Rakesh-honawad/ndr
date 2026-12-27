# Architecture

**The model proposes, code decides.** Only code writes to the TMS, after the customer confirms.

## Diagram
```mermaid
flowchart LR
  Customer[Customer chat] --> API
  Desk[Ops desk] --> API
  Eval[Eval hooks] --> API
  subgraph App[Spring Boot, one instance]
    API[Controllers] --> Service[ConversationService]
    Service --> Rules[Rules and address parser]
    Service --> Guard[PII and reply guards]
    Jobs[Auto-start, reminder, resend] --> Service
    Poller[NDR poller]
    Client[TmsClient and rate limiter]
  end
  Guard --> Gemini[Gemini]
  Service --> DB[(Postgres)]
  Poller --> DB
  Service --> Client
  Poller --> Client
  Client --> TMS[(TMS)]
```

| Package | Responsibility |
|---|---|
| `api` | Chat, desk and eval endpoints |
| `conversation` | State machine, rules, templates, brands, jobs |
| `llm` | Gemini calls, guards, token usage |
| `tms` | Client, rate limiter, poller, verification |

## Data model
```mermaid
erDiagram
  ndr_events ||--o{ conversations : "ndr_id"
  conversations ||--o{ messages : has
  conversations ||--o{ outbox : writes
  conversations ||--o{ timeline : logs
  conversations ||--o{ llm_usage : costs
  conversations ||--o{ ai_log : "sent to model"
  ndr_events {
    text ndr_id PK
    text awb
    jsonb payload
    boolean own
  }
  conversations {
    uuid id PK
    text awb
    text ndr_id
    text tenant_key_enc
    text state
    text language
    jsonb pending
    int decision_no
    timestamptz disputed_at
  }
  messages {
    bigint id PK
    text sender
    text body
  }
  outbox {
    text idempotency_key PK
    text action
    jsonb payload
    text status
    int attempts
  }
  timeline {
    bigint id PK
    text event
    jsonb detail
  }
  llm_usage {
    bigint id PK
    int input_tokens
    int output_tokens
    int calls
  }
  ai_log {
    bigint id PK
    text sent
    text result
  }
```

- `(tenant_key_enc, ndr_id)` is unique: one conversation per failure per tenant.
- `pending` holds the change waiting for a "yes".
- `outbox` is written before the TMS call, so an unclear write can be resent with the same key.
- Database triggers add timeline entries for every message and state change.
- Migrations are in `src/main/resources/db/migration`.

## Conversation states
`COLLECTING` → `CONFIRMING` → `RESOLVED`, with `HUMAN`, `CLOSED` and `OPTED_OUT` as exits.

## Trade-offs
| Chose | Over | Why | Cost |
|---|---|---|---|
| Rules first, model second | Model for every message | Predictable, cheap, less data shared | New phrasings can be missed |
| Code performs writes | Model calling tools | A model error cannot book anything | Less flexible |
| Templates | Free model replies | No invented promises | Sounds less natural |
| Outbox and read-back | Fire and retry | No double booking when a response is lost | Extra reads under a 30/min limit |
| Polling | Webhook receiver | The webhook drops events, so polling is needed anyway | Slower pickup |
| Postgres only | Queue and cache | One thing to run | Limited throughput |
| In-memory locks | Database locks | Simple and correct for one instance | Cannot scale out as is |
| Pattern-based PII guard | External PII service | Nothing leaves the server to be checked | Can miss unusual text |
| Web chat | WhatsApp | Testable within the time | Not the real channel |
