# Dellivery NDR Rescue

A chat agent that contacts customers after a failed delivery, fixes the problem and writes the result back to the TMS. Includes an ops desk.

## Architecture
```mermaid
flowchart LR
  TMS -->|poll| Poller --> DB[(Postgres)]
  Customer[Web chat / eval hooks] --> Service[ConversationService]
  Service --> Rules[Rules and address parser]
  Service -->|guarded text only| Gemini
  Service --> Outbox --> Client[TmsClient 30/min] --> TMS
  Desk[Ops desk] --> DB
```
When rules cannot read a reply, the model proposes the intent, day and slot; code validates them and asks the customer to confirm. It also answers order questions. It never writes to the TMS. The desk shows the masked text the model received.

## Run locally
Needs Java 21, Node 22 and Docker.
```
docker compose up -d
./mvnw spring-boot:run
cd frontend && npm install && npm run dev
```

## Settings
| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Postgres |
| `TMS_API_KEY` | Sandbox key for polling and chat |
| `GEMINI_API_KEY` | Optional; without it only rules are used |
| `APP_SECRET` | Encrypts tenant keys. Set it in production |
| `OPS_PASSWORD` | Desk login. Set it in production |
| `EVAL_ENABLED` | `true` enables `/api/eval/conversations` |

Brand tone, actions and languages are in `src/main/resources/brands.json`.

## Test
```
./mvnw test
node eval/run.mjs eval/holdout.jsonl 100
```
The eval needs the app running with `EVAL_ENABLED=true` (`APP_URL` sets the target). It creates its own sandbox tenant.

`eval/holdout.jsonl` has 100 hand-written messy cases. The rules were then fixed against it, so it is a regression set, not an unseen score.

## Safety
- Messages that look like addresses are parsed locally and not sent to the model. Phone numbers, emails and known names are masked.
- Opt-out is scoped to a phone number within a tenant.
- Model replies are rejected if they promise refunds, discounts or free delivery.

## Known limitations
- PII detection is pattern-based and can miss unusual addresses or names.
- Customer chat links are not authenticated; anyone with an AWB can open that chat.
- "Rebooked" does not mean delivered.
- One app instance only: conversation locks are in memory.
- No webhook receiver, message deduplication or voice calls.
- Slot end times (12:00, 16:00, 20:00) are assumed.
- AI cost excludes messaging charges.
