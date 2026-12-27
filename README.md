# Dellivery NDR Rescue

A chat agent that reaches customers after a failed delivery, agrees a fix in their language, writes it to the transport system (TMS) and gives the ops desk full control.

**Live:** https://ndr-u98j.onrender.com  |  **Ops desk:** https://ndr-u98j.onrender.com/#ops

> **The model proposes, code decides.** AI helps read unclear messages. Only code writes to the TMS, after the customer confirms.

## Contents
[Problem](#the-problem) · [Features](#features) · [Screens](#screens) · [Architecture](#architecture) · [TMS safety](#tms-safety) · [Privacy](#safety-and-privacy) · [API](#api) · [Run](#run-locally) · [Results](#test-results) · [Limitations](#known-limitations) · [Docs](#documentation)

## The problem
About 18% of cash-on-delivery shipments fail on the first attempt. Each return costs the brand ₹150–200. The manual desk reaches about 35% of customers, often too late. The pilot aims to bring RTO from 31% to below 24%.

## Features

### Customer chat
- Opening message based on the failure reason, with the customer's name and brand.
- English, Hindi, Hinglish and Tamil.
- New day and slot, corrected address with pincode check, switch to online payment, or confirmed return.
- Every change is confirmed before it is written.
- Sundays, passed slots and dates beyond 3 days are refused; the slot is rechecked at booking.
- STOP opt-out, polite close on abuse, one reminder and then the desk.
- "Talk to a real person", with a warning about waiting.

### Ops desk
- Funnel metrics, AI cost per rescue and share handled without AI.
- Search and filters by reason, state and disputed attempt.
- **Needs attention** inbox without pop-ups.
- Take over, reply, return to agent, close chat.
- Write receipts, timeline, "what the AI received" and courier remark.

### Platform
- Per-brand tone, allowed actions and languages (`brands.json`).
- "Courier never came" detection, recorded without accusing anyone or writing to the TMS.
- Automated eval hooks and test sets.

## Screens
These are rendered from the app's frontend with **sample data**, not live customers or results.

### 1. Customer books a new slot
<img src="docs/images/customer-booking.png" width="320" alt="Customer chat booking a delivery slot">

The opening names the customer and brand. A short Hinglish reply is read, confirmed with an exact date, and booked only after "haan".

### 2. Asking for a real person
<img src="docs/images/customer-confirm-person.png" width="320" alt="Confirmation before connecting to a person">

The option is always visible above the message box. A confirmation explains the wait and that the assistant will stop, so it is not pressed by accident.

### 3. Waiting for the executive
<img src="docs/images/customer-waiting.png" width="320" alt="Waiting strip in customer chat">

A status strip shows the request is queued. The customer can keep typing.

### 4. Desk sign-in
![Ops desk login](docs/images/desk-login.png)

The desk is protected by `OPS_PASSWORD`.

### 5. Desk overview
![Ops desk with metrics and conversation list](docs/images/desk-overview.png)

Metric cards show the funnel from contacted to rebooked. The list shows customer, brand, value, attempt and state, with cases needing the desk first.

### 6. Handling one conversation
![Conversation with takeover controls and receipts](docs/images/desk-conversation.png)

The centre holds the chat and controls, with the courier remark and any dispute badge above it. The right side shows what the AI saw, each TMS write with its status and idempotency key, and the timeline.

### 7. Needs attention
![Needs attention inbox](docs/images/desk-needs-attention.png)

Unanswered handovers, requests for a person first, then the longest waiting. One click opens the chat.

## Architecture
```mermaid
flowchart LR
  subgraph Clients
    Chat[Customer chat]
    Desk[Ops desk]
    Eval[Eval hooks]
  end
  subgraph App[Spring Boot]
    API[Controllers] --> Service[ConversationService]
    Service --> Rules[Rules and address parser]
    Service --> Guard[PII and reply guards]
    Poller[NDR poller]
    Jobs[Auto-start, reminder, resend]
    Client[TmsClient + rate limiter]
  end
  Chat --> API
  Desk --> API
  Eval --> API
  Guard --> Gemini[Gemini Flash-Lite]
  Jobs --> Service
  Service --> DB[(Postgres)]
  Poller --> DB
  Service --> Client --> TMS[(TMS)]
  Poller --> Client
```

### One booking, end to end
```mermaid
sequenceDiagram
  participant C as Customer
  participant A as Agent
  participant D as Postgres
  participant T as TMS
  C->>A: kal shaam
  A->>C: Book 28 Dec evening? Reply yes
  C->>A: haan
  A->>D: Save intent and idempotency key
  A->>T: Re-attempt (Idempotency-Key)
  alt response received
    T-->>A: Shipment state
  else outcome unclear
    A->>T: Read the shipment back
  end
  A->>D: Store result and timeline
  A->>C: Done, only if verified
```

### Conversation states
```mermaid
stateDiagram-v2
  [*] --> COLLECTING
  COLLECTING --> CONFIRMING: details valid
  CONFIRMING --> RESOLVED: yes, verified
  CONFIRMING --> COLLECTING: no or change
  COLLECTING --> HUMAN: unclear, silent or asked
  CONFIRMING --> HUMAN: write not verified or asked
  HUMAN --> COLLECTING: return to agent
  HUMAN --> CLOSED: desk closes
  COLLECTING --> CLOSED: abuse
  COLLECTING --> OPTED_OUT: STOP
  CONFIRMING --> OPTED_OUT: STOP
```

### How a reply is read
1. STOP, then chat state.
2. Rules for yes/no, dates, slots, payment, return and requests for a person.
3. Address-like text is parsed in code and kept from the model.
4. Only the remainder goes to the model, which proposes intent, day and slot.

## TMS safety
| Risk | Handling |
|---|---|
| 30 calls a minute | Sliding-window limiter per key; background work pauses first |
| 500s, timeouts, 429 | Up to 4 attempts, doubling delay, `Retry-After` honoured |
| Lost response | Same idempotency key, then read the shipment to verify |
| Crash mid-write | Pending writes are resent by a job |
| Reused key ignoring a change | New key for each confirmed decision |
| Pagination | 50 per page, following `next_page` |

## Safety and privacy
- Phone numbers, emails and names are masked; detected addresses are not sent to the model.
- Model replies cannot promise refunds, discounts or free delivery.
- STOP is scoped per phone and tenant.
- Tenant keys are encrypted at rest.

## Tech stack
Java 21, Spring Boot, Postgres 16, Flyway, React with Vite, Gemini Flash-Lite, JUnit 5, Docker on Render.

## Project structure
```
src/main/java/com/dellivery/ndr/
  api/           chat, desk and eval endpoints
  conversation/  state machine, rules, templates, brands, jobs
  llm/           Gemini, PII guard, reply guard, usage
  tms/           client, rate limiter, poller, verification
src/main/resources/  migrations, brands.json
frontend/            React app
eval/                test sets and runner
docs/                detailed documentation
```

## API
| Method | Path (under `/api`) | Purpose |
|---|---|---|
| POST | `/eval/conversations` | `{awb, tms_api_key}` starts a chat (needs `EVAL_ENABLED`) |
| POST | `/eval/conversations/{id}/messages` | `{text}` returns the agent's replies |
| POST | `/chat/start` | Open a customer chat |
| GET, POST | `/chat/{id}/messages` | Read and send |
| GET | `/chat/shipments` | Demo shipment list (password) |
| GET | `/ops/conversations`, `/ops/conversations/{id}` | List and detail |
| POST | `/ops/conversations/{id}/takeover`, `resume`, `reply`, `close` | Desk actions |
| GET | `/ops/attention`, `/ops/metrics` | Inbox and metrics |

Desk endpoints need the `X-Ops-Key` header.

## Run locally
Needs Java 21, Node 22 and Docker.
```
docker compose up -d
./mvnw spring-boot:run
cd frontend && npm install && npm run dev
```

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Postgres |
| `TMS_API_KEY` | Sandbox key |
| `GEMINI_API_KEY` | Optional; rules only without it |
| `APP_SECRET`, `OPS_PASSWORD` | Set both in production |
| `EVAL_ENABLED` | Enables eval hooks |

## Test results
```
./mvnw test
node eval/run.mjs eval/holdout.jsonl 100
```
Set `APP_URL` to test a deployment.

| Set, live site, 27 Dec | Result |
|---|---|
| 100 hand-written messy cases | 99/100 |
| First 45 pilot-pack samples | 45/45 |
| 34 fresh cases, first run before any tuning | 21/34 |
| 26 harder cases, first run (stricter scoring) | 19/26 |

The first-run figures are the better guide to unseen messages. Gaps they found were fixed afterwards. The rules were tuned on these sets, so unseen messages will likely score lower.

## Known limitations
- PII and phrase detection are pattern-based.
- Customer chat links are not signed: anyone with an AWB can open the chat.
- Web chat stands in for WhatsApp; no voice calls or webhook receiver.
- No message deduplication; one app instance only.
- "Rebooked" does not mean delivered. Slot end times are assumed.
- AI cost excludes messaging charges; metrics include test traffic.

## Next steps
Signed expiring links, WhatsApp, delivery-outcome tracking, message deduplication, shared locks for multiple instances.

## Documentation
| Document | Covers |
|---|---|
| [Discovery](docs/discovery.md) | Users, metrics, scope, risks |
| [Architecture](docs/architecture.md) | Components and data |
| [TMS integration](docs/tms-integration.md) | Limits, retries, safe writes |
| [Conversation agent](docs/conversation-agent.md) | How replies are handled |
| [Safety](docs/safety.md) | Privacy and opt-out |
| [Ops console](docs/ops-console.md) | Desk features and metrics |
| [Testing and deployment](docs/testing-and-deployment.md) | Tests and settings |
| [Walkthrough](docs/walkthrough.md) | Incident role-play, trade-offs, week 1 |
