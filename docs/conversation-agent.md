# Conversation agent

## Opening
The first message depends on the failure reason, names the customer (from the order) and the brand, and offers STOP.

## Understanding a reply
1. STOP is checked first.
2. Opted-out, closed and with-desk chats are handled.
3. Rules read yes/no, day, date, slot, payment, return, greetings and abuse.
4. Text that looks like an address is parsed in code.
5. Only what is left goes to the model, which proposes an intent, day and slot.

## What the customer can do
| Outcome | Conditions |
|---|---|
| New delivery slot | Today to 3 days ahead, no Sunday, slot not over |
| New address | 6-digit serviceable pincode; landmark collected |
| Pay online | TMS provides the link |
| Return | Confirmed first |

Every change is confirmed back first. The slot is checked again at the moment of booking. Slot end times are assumed: 12:00, 16:00 and 20:00.

## Silence, people and endings
- One reminder after 30 minutes, then the desk.
- "Talk to a person" or a similar request hands over to a Delivery Support Executive.
- The agent stays quiet once a person has replied.
- Abuse is closed politely.
- "Courier never came" is flagged for the desk. It is not verified and writes nothing.

## Brands
`src/main/resources/brands.json` sets tone, allowed actions and languages.
