# Architecture

## Principle
**The model proposes, code decides.** The AI helps read unclear messages. Only code writes to the TMS, after the customer confirms.

## Parts
```mermaid
flowchart LR
  TMS -->|poll| Poller --> DB[(Postgres)]
  Chat[Customer chat] --> Service[ConversationService]
  Eval[Eval hooks] --> Service
  Service --> Rules[Rules and address parser]
  Service -->|guarded text| Gemini
  Service --> Outbox --> Client[TmsClient] --> TMS
  Jobs[Auto-start, reminder, resend] --> Service
  Desk[Ops desk] --> DB
```

| Package | Responsibility |
|---|---|
| `tms` | TMS client, rate limiter, poller, verification |
| `conversation` | State machine, rules, templates, brand config, jobs |
| `llm` | Gemini calls, PII guard, reply guard, token usage |
| `api` | Chat, desk and eval endpoints |

Stack: Java 21, Spring Boot, Postgres with Flyway, React (Vite), Gemini Flash-Lite.

## Conversation states
| State | Meaning |
|---|---|
| `COLLECTING` | Waiting for details |
| `CONFIRMING` | Waiting for yes or no to an exact change |
| `RESOLVED` | Change written and verified |
| `HUMAN` | With the desk |
| `CLOSED` | Ended |
| `OPTED_OUT` | Customer sent STOP |

## Data
`conversations`, `messages`, `outbox` (every TMS write), `timeline`, `ndr_events`, `llm_usage`, `ai_log` (text sent to the model).

## Why these choices
- Postgres holds state and the outbox, so no queue or cache is needed for one instance.
- Rules run before the model: they are predictable and cost nothing.
- Conversation locks are in memory, so the app runs as a single instance.
