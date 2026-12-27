# Testing and deployment

## Tests
```
docker compose up -d
./mvnw test
```
Covers rules, opt-out, address guarding, disputes and the TMS client. The live Gemini test runs only with `GEMINI_API_KEY` set.

## Evaluation
```
APP_URL=<url> node eval/run.mjs eval/holdout.jsonl 100
APP_URL=<url> node eval/run.mjs eval/pack/sample_conversations.jsonl 45
```
The sample file comes from the pilot pack.

| Set (live site, 27 Dec) | Result |
|---|---|
| 100 hand-written messy cases | 99/100 |
| First 45 pack samples | 45/45 |
| 34 fresh cases, first run before any tuning | 21/34 |
| 26 harder cases, first run (stricter scoring) | 19/26 |

The first-run figures are the better guide to unseen messages. Gaps they found were fixed afterwards. The rules were tuned on these sets, so unseen messages will likely score lower.

## Deployment
Render builds the `Dockerfile`: the React app is built, packaged into the Spring Boot jar and run on Java 21 in IST.

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` (or `SPRING_DATASOURCE_*`) | Postgres |
| `TMS_API_KEY` | Polling and chat |
| `GEMINI_API_KEY` | Optional; rules only without it |
| `APP_SECRET`, `OPS_PASSWORD` | Key encryption and desk login |
| `EVAL_ENABLED` | Enables eval hooks |

Database migrations run at start-up.
