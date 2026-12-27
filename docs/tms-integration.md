# TMS integration

## Reading
- The poller reads open NDRs, 50 per page, one page every 4 seconds, following `next_page` and then starting again.
- A failed page is retried on the next run.
- Events are stored by `ndr_id`, so repeats do not duplicate.

## Rate limit
- 30 calls per 60 seconds per API key (sliding window).
- The poller stops when 12 or fewer calls are left, and auto-start when 10 or fewer are left, so customer actions keep room.

## Retries
- Up to 4 attempts on network errors, 429 and 5xx, starting at 500 ms and doubling. No jitter.
- On 429 the `Retry-After` header is used.

## Writing safely
1. Take the next decision number for the conversation.
2. Save the key (`conversation id-number`) and body in `outbox` as `pending`.
3. Send with the `Idempotency-Key` header. Retries reuse the same key and body.
4. If the outcome is unclear, read the shipment and check whether the change is there.
5. Tell the customer it is done only when the TMS shows it.

| Result | Outbox status |
|---|---|
| Done and verified | `done` |
| Unknown | `pending`, resent later with the same key (up to 5 attempts) |
| Rejected or mismatched | `failed` |

The sandbox accepts a reused key with a changed body but ignores the change. That is why each new confirmed decision gets a new key and replies are compared with the request.
