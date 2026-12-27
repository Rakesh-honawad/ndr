# Safety

## Personal data
- Phone numbers, emails and the customer's name are masked before model calls.
- Messages that look like addresses are not sent to the model.
- The desk shows exactly what the model received.
- Tenant API keys are stored encrypted with `APP_SECRET`.

## Promises
Model-written replies are rejected if they mention refunds, discounts or free delivery, include links, claim an action was done, or contain numbers not in the shipment facts.

## Opt-out
STOP phrases in English, Hinglish, Hindi and Tamil opt out the phone number within that tenant. No further messages or reminders are sent.

## Access
The desk needs `OPS_PASSWORD`. Eval endpoints exist only when `EVAL_ENABLED=true`.

## Limits
- Detection is pattern-based and can miss unusual names, addresses or wording.
- Customer chat links are not signed: anyone with an AWB can open that chat.
