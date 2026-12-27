# Ops console (`/#ops`)

| Feature | Use |
|---|---|
| Needs attention | Handed-over chats not yet answered; requests for a person first |
| Search and filters | AWB, failure reason, state, disputed attempts |
| Take over / reply | The agent stops; replies show as Delivery Support Executive |
| Return to agent | Automation resumes |
| Close chat | Ends the chat; no TMS write |
| Receipts | Payload, status and idempotency key of each write |
| Timeline | Events in order |
| AI receipts | Masked text sent to the model |
| Courier remark | Shown with the disputed-attempt badge |

## Metrics
| Metric | Meaning |
|---|---|
| Contacted / Replied / Confirmed | Chats started, answered, and with a confirmed change |
| Rebooked or prepaid | Verified booking or payment switch; not proof of delivery |
| Waiting for desk / Opted out | Current counts |
| Avg time to rebook | From first message to booking |
| AI cost per rescue | Measured tokens at list price, assumed ₹96 per dollar; excludes messaging |
| Handled without AI | Share of customer messages needing no model call |

Test traffic is included in these numbers.
