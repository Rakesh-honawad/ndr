# Walkthrough

## A wrong re-schedule, in 90 seconds
**Report:** "The courier came in the morning, but the customer asked for evening."

1. **Find it:** search the AWB on the desk.
2. **Read it:** the chat shows what the customer said, the write receipt shows the date, slot, status and idempotency key, and the timeline shows the order of events.
3. **Act:** take over, apologise without promising compensation, and book the correct slot with the courier team.
4. **Cause:** check whether the confirmation message showed the wrong slot (understanding) or the TMS shows a different one (write).
5. **Prevent:** add the customer's wording to `eval/holdout.jsonl` and a test, then fix the rule.

## Trade-offs
- Rules before the model: predictable and cheap, but phrasing they miss needs a model or a person.
- Code writes, never the model.
- Polling instead of webhooks, because the webhook drops events anyway.
- Voice left out to protect safety and write correctness.

## Week 1 measures
Reply rate, confirmation drop-off, wrong-write rate, handoff rate, time to first contact, delivery after re-attempt.
