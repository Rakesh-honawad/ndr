# Walkthrough

## Role-play: a wrong re-schedule, to the ops head
"Ritu, a parcel was booked for the morning although the customer says they asked for the evening. I have found the chat by AWB and I am reading three things: what the customer typed, the confirmation we sent back, and the write receipt with its slot and status.

If our confirmation said morning and they agreed, we misread or explained it badly. If it said evening and the TMS shows morning, the write is at fault.

The impact is one missed attempt and an unhappy customer. Now: the desk takes over, apologises without promising compensation, and fixes the slot with the courier team. Then: I add their wording as a test, fix the cause, and check other writes for the same pattern. I will report back with the finding, not a guess."

## Scoping trade-offs
| Chose | Over | Cost |
|---|---|---|
| Rules first | Model for everything | Unusual wording needs the model or a person |
| Code writes | Agent with tools | Less flexible, far safer |
| Polling | Webhook plus polling | Slightly slower pickup |
| Web chat | WhatsApp | Not the real channel yet |
| One instance | Distributed | Cannot scale out as is |

## Week 1 of a real rollout
| Measure | Why |
|---|---|
| Time to first contact | The 30-minute promise |
| Reply rate | Is chat reaching people |
| Confirmation drop-off | Where customers give up |
| Wrong-write rate | Must stay at zero |
| Handoff rate and desk response time | Workload |
| Delivery after re-attempt | Real success, not bookings |
| RTO rate and cost per rescue | The business case |
