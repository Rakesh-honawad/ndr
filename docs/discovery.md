# Dellivery NDR Rescue: discovery note

## Problem
About 18% of cash-on-delivery shipments fail on the first attempt. Each return-to-origin (RTO) costs the brand ₹150–200, and brands are leaving over RTO rates.

## Users
- **Customer:** replies on chat in English, Hindi (Devanagari), Hinglish or Tamil. Some are angry or abusive.
- **NDR desk (lead: Fatima):** watches conversations and takes over.
- **Head of last-mile operations (Ritu):** tracks rescues and cost.
- **TMS engineer (Karan):** owns the system we read from and write to.

## Today
A 40-person desk in Gurugram calls from a spreadsheet. They reach about 35% of customers, often after the shipment is already marked for return.

## Success metrics (4 weeks)
| Metric | Now | Target |
|---|---|---|
| RTO rate on pilot brands | 31% | below 24% |
| Re-attempt success | not given | above 70% |
| Median time to resolve | not given | under 2 hours |
| Time to first contact | not given | within 30 minutes |
| Cost per rescued shipment | not given | ₹10 or less, or explain why |

In the pilot, **rescued** means a re-attempt was booked or the order moved to prepaid. It does not prove the parcel was delivered.

## Scope
- Ingest NDR events by polling (no webhook receiver yet).
- Chat agent: new slot, corrected address, switch to prepaid, confirmed RTO.
- One reminder, then hand to the desk.
- Ops console with filters, takeover, timeline and metrics.

## Not in scope
- Real WhatsApp integration (a web chat stands in).
- Sending payment links (the TMS does this).
- Refunds, discounts or free delivery.
- Voice calls (bonus, only if time allows).

## Rules
- Re-attempts: today to 3 days ahead (IST), no Sundays; morning, afternoon or evening.
- No customer phone numbers or addresses in third-party AI logs.
- STOP opts the customer out for good.
- RTO only after the customer confirms. Don't argue with "I never ordered this".
- Check pincode serviceability before writing an address.

## Risks
| Risk | Mitigation |
|---|---|
| Write succeeds but the response is lost | Save intent first, retry with the same key, read the shipment back to verify |
| Reused key silently ignores a change | New key per confirmed decision; compare reply with request |
| 30 requests per minute per key | Per-key limiter; background sync pauses when the budget is low |
| Webhook drops events | Always poll as well |
| Address leaks to the LLM | Parse addresses in code; ask again or hand to desk |
| "stop wasting my time" read as opt-out | Separate STOP phrases from abuse |
| Sample conversations are templated | Add our own messy test cases |