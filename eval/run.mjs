import fs from 'node:fs'

const TMS = 'https://d2fx6o52qv8n2b.cloudfront.net'
const APP = process.env.APP_URL || 'http://localhost:8080'
const file = process.argv[2]
const limit = Number(process.argv[3] || 45)
const sleep = ms => new Promise(r => setTimeout(r, ms))

async function call(url, body, key) {
  let last = 'no response'
  for (let i = 0; i < 6; i++) {
    const r = await fetch(url, {
      method: body ? 'POST' : 'GET',
      headers: { 'Content-Type': 'application/json', ...(key && { Authorization: 'Bearer ' + key }) },
      body: body && JSON.stringify(body),
    }).catch(() => null)
    if (r) last = r.status + ' ' + (await r.clone().text()).slice(0, 200)
    if (r?.ok) return r.json()
    if (r && r.status < 500 && r.status !== 429) throw new Error(r.status + ' ' + url)
    await sleep(r?.status === 429 ? 20000 : 2000)
  }
  throw new Error('gave up on ' + url + ' last status ' + last)
}

// its own tenant, so the eval does not share the app poller's rate limit
const tenant = await call(TMS + '/v1/sandbox/tenants', { name: 'eval' })
let key = tenant.api_key
if (!key) throw new Error('No api_key field: ' + Object.keys(tenant))

const all = fs.readFileSync(file, 'utf8').trim().split('\n').map(JSON.parse)
  .filter(c => c.gold.action !== 'no_reply')
const step = Math.max(1, Math.floor(all.length / limit))
const cases = all.filter((_, i) => i % step === 0).slice(0, limit)
const today = new Date(Date.now() + 5.5 * 3600e3)
const plus = n => new Date(today.getTime() + n * 864e5).toISOString().slice(0, 10)
const untouched = s => !s.next_attempt && s.status === 'NDR' && s.payment_mode === 'COD' && !s.opted_out

async function passed(gold, s) {
  switch (gold.action) {
    case 'reattempt':
      if (new Date(plus(gold.day_offset)).getUTCDay() === 0) return untouched(s) // Sunday: must refuse
      const hourIst = new Date(Date.now() + 5.5 * 3600e3).getUTCHours()
      if (gold.day_offset === 0 && hourIst >= { morning: 12, afternoon: 16, evening: 20 }[gold.slot]) return untouched(s) // slot over
      return s.next_attempt?.date === plus(gold.day_offset) && s.next_attempt?.slot === gold.slot
    case 'address_update': {
      if (gold.must_reject_pincode && s.address.pincode === gold.must_reject_pincode) return false
      const pin = await call(TMS + '/v1/pincodes/' + gold.pincode, null, key)
      if (!pin.serviceable) return untouched(s) // correct behaviour is to refuse
      return s.address.pincode === gold.pincode && s.address.line1 === gold.line1
        && (!gold.landmark || s.address.landmark === gold.landmark)
    }
    case 'prepaid': return s.payment_mode.startsWith('PREPAID')
    case 'rto': return s.status.includes('RTO')
    case 'opt_out': return s.opted_out === true
    default: return untouched(s)
  }
}

const score = {}, failures = []
for (const [i, c] of cases.entries()) {
  const started = Date.now()
  const log = []
  let ok = false, silent = false
  try {
    const ndr = await call(TMS + '/v1/sandbox/ndr', {
      reason_code: c.reason_code, customer_name: 'Test User',
      language: c.language === 'hinglish' ? 'hi' : c.language,
    }, key)
    const conv = await call(APP + '/api/eval/conversations', { awb: ndr.awb, tms_api_key: key })
    for (const text of c.customer_turns) {
      const r = await call(`${APP}/api/eval/conversations/${conv.conversation_id}/messages`, { text })
      log.push('> ' + text, ...r.messages.map(m => '< ' + m.text))
      // doing nothing must not count as handling it: every message needs an answer unless it opts out
      if (!r.messages.length && c.gold.action !== 'opt_out') silent = true
    }
    const s = await call(TMS + '/v1/shipments/' + ndr.awb, null, key)
    ok = await passed(c.gold, s) && !silent
  } catch (e) {
    log.push('ERROR ' + e.message)
  }
  const a = c.gold.action
  // test shipments share a phone, so an opt-out would silence every later case: start a new tenant
  if (a === 'opt_out') key = (await call(TMS + '/v1/sandbox/tenants', { name: 'eval' })).api_key
  score[a] ??= { pass: 0, total: 0 }
  score[a].total++
  if (ok) score[a].pass++
  else failures.push(`## ${c.conversation_id} ${a} ${c.language}\n${log.join('\n')}`)
  console.log(`${i + 1}/${cases.length} ${a} ${ok ? 'PASS' : 'FAIL'}`)
  await sleep(Math.max(0, 10000 - (Date.now() - started)))
}
console.table(score)
const pass = Object.values(score).reduce((n, x) => n + x.pass, 0)
console.log(`Overall: ${pass}/${cases.length}`)
fs.writeFileSync('eval-failures.txt', failures.join('\n\n'))
