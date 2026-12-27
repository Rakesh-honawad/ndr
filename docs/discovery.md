# Discovery note

## Problem
About 18% of cash-on-delivery shipments fail on the first attempt (an NDR). Each return-to-origin (RTO) costs the brand ₹150–200 in freight, and brands are leaving over RTO rates.

## Users
| User | Needs |
|---|---|
| Customer | Fix a failed delivery quickly, in English, Hindi, Hinglish or Tamil |
| NDR desk (lead: Fatima) | See every chat, know which need a person, take over |
| Ops head (Ritu) | Know how many parcels were rescued and at what cost |
| TMS engineer (Karan) | No duplicate bookings, no abuse of the rate limit |

## Today
A 40-person desk in Gurugram calls from a spreadsheet and reaches about 35% of customers, often after the parcel is already marked for return.

## Success metrics (4 weeks)
| Metric | Now | Target |
|---|---|---|
| RTO rate on pilot brands | 31% | below 24% |
| Re-attempt success | not given | above 70% |
| Median time to resolve | not given | under 2 hours |
| Time to first contact | not given | within 30 minutes |
| AI cost per rescue | not given | within ₹10 |

In the pilot, **rescued** means a re-attempt was booked or the order moved to prepaid. It does not prove delivery.

## Scope
- Poll NDR events and start a chat for each new one.
- Collect a new slot, a corrected address, a switch to prepaid or a confirmed return.
- One reminder, then hand to the desk.
- Ops console with filters, takeover, timeline and metrics.

## Not in scope
- Real WhatsApp (a web chat stands in) and voice calls.
- A webhook receiver: polling is needed anyway because the webhook drops events.
- Refunds, discounts or free delivery.

## Rules from the client
- Re-attempts from today to 3 days ahead, no Sundays; morning, afternoon or evening.
- No customer phone numbers or addresses in third-party AI logs.
- After STOP, never message again.

## Risks
| Risk | Mitigation |
|---|---|
| A write succeeds but the response is lost | Save intent, reuse the key, read the shipment back |
| A reused key silently ignores a change | New key per confirmed decision |
| 30 requests a minute | Per-key limiter; background work pauses first |
| Address reaches the AI | Detect and parse it in code |
| Sample chats are templated | Add our own messy cases |
