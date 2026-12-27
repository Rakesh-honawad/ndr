# Dellivery NDR Rescue

A chat agent that reaches customers after a failed delivery, agrees a fix in their language, writes it to the transport system (TMS) and gives the ops desk full control.

**Live:** https://ndr-u98j.onrender.com  |  **Ops desk:** https://ndr-u98j.onrender.com/#ops

## Test login
| Where | Login |
|---|---|
| [Ops desk](https://ndr-u98j.onrender.com/#ops) | Password: `dev` |
| [Customer chat](https://ndr-u98j.onrender.com/#ops) | No password: pick a shipment from **Demo: open a customer link** on the desk |

This is a shared demo login for reviewers. The deployment holds sandbox test data only. A real rollout needs individual accounts and a strong password.

> **The model proposes, code decides.** AI helps read unclear messages. Only code writes to the TMS, after the customer confirms.

## Contents
[Problem](#the-problem) · [Features](#features) · [Screens](#screens) · [Architecture](#architecture) · [TMS safety](#tms-safety) · [Privacy](#safety-and-privacy) · [API](#api) · [Setup](#setup) · [Status](#feature-status) · [AI usage](#ai-usage-log) · [Results](#test-results) · [Limitations](#known-limitations) · [Docs](#documentation)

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

## Setup
Needs Java 21, Node 22 and Docker.

```
git clone https://github.com/Rakesh-honawad/ndr.git
cd ndr
docker compose up -d
```
Copy `.env.example` to `.env` and fill in your values. The app reads environment variables, not the file itself, so load it first.

PowerShell:
```
Get-Content .env | Where-Object { $_ -match '^\w+=.' } | ForEach-Object { $n,$v = $_ -split '=',2; Set-Item "env:$n" $v }
.\mvnw.cmd spring-boot:run
```
macOS or Linux:
```
set -a; . ./.env; set +a
./mvnw spring-boot:run
```
Then, in a second terminal:
```
cd frontend
npm install
npm run dev
```

## Required endpoints
Implemented with the exact paths and field names from the brief, enabled by `EVAL_ENABLED=true`.

| Method and path | Request | Response |
|---|---|---|
| `POST /api/eval/conversations` | `{"awb", "tms_api_key"}` | `{"conversation_id", "messages": [{"text"}]}` |
| `POST /api/eval/conversations/{id}/messages` | `{"text"}` | `{"messages": [{"text"}]}` |

## Feature status
| Requirement | Status | Notes |
|---|---|---|
| M1 Discovery note | Done | [docs/discovery.md](docs/discovery.md) |
| M2 TMS client | Done | Polling; no retry jitter |
| M3 Conversation agent | Done | A missing landmark is not asked for separately |
| M4 Write-back and timeline | Done | |
| M5 Ops console | Done | Metrics include test traffic |
| M6 Safety | Done | Pattern-based detection |
| G1 Eval harness and cost | Done | AI cost only |
| G2 Per-brand config | Done | `brands.json` |
| Bonus: pincode check | Done | |
| Bonus: Tamil and Hindi script | Done | |
| Bonus: voice call | Not built | |

## AI usage log
**AI in the product:** Gemini 3.5 Flash-Lite proposes an intent, day and slot when rules cannot read a reply, and answers order questions. Guards and code control what it sees and does. The text sent to it is stored and shown on the desk.

**AI used to build it:**

| When | Tool | Used for | How it was checked |
|---|---|---|---|
| 26–27 Dec | Claude (Anthropic) | Code audit; patches for safety, conversation rules, desk features and UI; tests; test cases; documentation and screenshots | Live-site eval runs and manual checks |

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
| [Architecture](ARCHITECTURE.md) | Diagram, data model, trade-offs |
| [TMS integration](docs/tms-integration.md) | Limits, retries, safe writes |
| [Conversation agent](docs/conversation-agent.md) | How replies are handled |
| [Safety](docs/safety.md) | Privacy and opt-out |
| [Ops console](docs/ops-console.md) | Desk features and metrics |
| [Testing and deployment](docs/testing-and-deployment.md) | Tests and settings |
| [Walkthrough](docs/walkthrough.md) | Incident role-play, trade-offs, week 1 |
