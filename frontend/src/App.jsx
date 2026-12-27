import { useEffect, useRef, useState } from 'react'

const api = async (path, body, key) => {
  const r = await fetch('/api' + path, {
    method: body ? 'POST' : 'GET',
    headers: { 'Content-Type': 'application/json', ...(key && { 'X-Ops-Key': key }) },
    body: body && JSON.stringify(body),
  })
  if (!r.ok) throw new Error(r.status)
  const t = await r.text()
  return t ? JSON.parse(t) : null
}

function usePoll(fn, deps) {
  const [data, set] = useState(null)
  useEffect(() => {
    let live = true
    set(null)
    const run = () => fn().then(d => live && set(d)).catch(() => {})
    run()
    const t = setInterval(run, 2000)
    return () => { live = false; clearInterval(t) }
  }, deps)
  return data
}

function Thread({ list, mine, typing }) {
  const end = useRef(null)
  useEffect(() => { end.current?.scrollIntoView() }, [list?.length, typing])
  return (
    <div className="thread">
      {(list || []).map(m => (
        <div key={m.id} className={'bubble ' + (mine.includes(m.sender) ? 'out' : 'in')}>
          {m.sender === 'human' && <small className="who">Delivery Support Executive</small>}{m.body}
        </div>
      ))}
      {typing && <div className="bubble in muted">typing...</div>}
      <div ref={end} />
    </div>
  )
}

function Composer({ onSend, disabled, hint }) {
  const [text, set] = useState('')
  const submit = async e => {
    e.preventDefault()
    const t = text.trim()
    if (!t) return
    set('')
    try { await onSend(t) } catch { set(t) }
  }
  return (
    <form className="composer" onSubmit={submit}>
      <input value={text} disabled={disabled} placeholder={hint} onChange={e => set(e.target.value)} />
      <button disabled={disabled || !text.trim()}>Send</button>
    </form>
  )
}

function Customer({ awb }) {
  const [id, setId] = useState(null)
  const [pending, setPending] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => {
    api('/chat/start', { awb }).then(r => setId(r.conversation_id))
      .catch(() => setError('This link is not valid. Please check your message.'))
  }, [awb])
  const msgs = usePoll(() => id ? api(`/chat/${id}/messages`) : Promise.resolve([]), [id])
  const send = async text => {
    setPending(text)
    try { await api(`/chat/${id}/messages`, { text }) } finally { setPending(null) }
  }
  const shown = [...(msgs || [])]
  if (pending && shown.at(-1)?.body !== pending && shown.at(-2)?.body !== pending)
    shown.push({ id: 'pending', sender: 'customer', body: pending })
  const [asking, setAsking] = useState(false)
  // where the chat stands, judged from the last reply the customer got
  const last = shown.filter(m => m.sender !== 'customer').at(-1)
  const connected = last?.sender === 'human'
  const waiting = !connected && /Support Executive|our team|हमारी टीम|hamari team|எங்கள் குழு|சப்போர்ட்/.test(last?.body || '')
  return (
    <div className="phone">
      <header><span className="avatar">D</span><div><b>Dellivery Support</b><small>{connected ? 'Delivery Support Executive' : 'Automated delivery assistant'}</small></div></header>
      {error ? <p className="empty">{error}</p> : <Thread list={shown} mine={['customer']} typing={!!pending} />}
      {waiting && <div className="status"><i />Waiting for a support executive. You can keep typing; they will see it.</div>}
      {!error && !waiting && !connected && (asking
        ? <div className="ask" role="alertdialog" aria-label="Connect to a person">
            <b>Chat with a real person?</b>
            <p>You may have to wait until an executive is free. The assistant will stop replying, so use this only if it could not help.</p>
            <div><button onClick={() => setAsking(false)}>Keep using the assistant</button>
              <button className="primary" disabled={!!pending} onClick={() => { setAsking(false); send('Talk to a person').catch(() => {}) }}>Yes, connect me</button></div>
          </div>
        : <button className="person" disabled={!id} onClick={() => setAsking(true)}>Need more help? <u>Talk to a real person</u></button>)}
      <Composer onSend={send} disabled={!id} hint="Type a message" />
    </div>
  )
}

function Login({ onLogin }) {
  const [value, set] = useState('')
  const [bad, setBad] = useState(false)
  const submit = async e => {
    e.preventDefault()
    try { await api('/ops/metrics', null, value); onLogin(value) } catch { setBad(true) }
  }
  return (
    <form className="login" onSubmit={submit}>
      <h2>NDR desk</h2>
      <input type="password" placeholder="Password" value={value} onChange={e => set(e.target.value)} />
      <button>Sign in</button>
      {bad && <p>Wrong password</p>}
    </form>
  )
}

function Ops() {
  const [key, setKey] = useState('')
  const [filter, setFilter] = useState('')
  const [reason, setReason] = useState('')
  const [q, setQ] = useState('')
  const [disputed, setDisputed] = useState('')
  const [sel, setSel] = useState(null)
  const [alerts, setAlerts] = useState(false)
  const attention = usePoll(() => key ? api('/ops/attention', null, key) : Promise.resolve([]), [key])
  const waiting = attention?.[0]?.total || 0
  useEffect(() => { document.title = (waiting ? `(${waiting}) ` : '') + 'Dellivery Support' }, [waiting])
  const list = usePoll(() => key ? api('/ops/conversations?' + new URLSearchParams({ state: filter, reason, q, disputed }), null, key) : Promise.resolve([]), [key, filter, reason, q, disputed])
  const m = usePoll(() => key ? api('/ops/metrics', null, key) : Promise.resolve(null), [key])
  const d = usePoll(() => sel ? api('/ops/conversations/' + sel.id, null, key) : Promise.resolve(null), [sel?.id])
  const ships = usePoll(() => key ? api('/chat/shipments', null, key) : Promise.resolve([]), [key])
  if (!key) return <Login onLogin={setKey} />
  const current = (list || []).find(c => c.id === sel?.id) || sel
  return (
    <div className="desk">
      <header>
        <b>Dellivery NDR desk</b>
        <button className={'bell' + (waiting ? ' hot' : '')} aria-expanded={alerts} onClick={() => setAlerts(!alerts)}>
          Needs attention <span>{waiting}</span>
        </button>
        <select value="" onChange={e => window.open('#/c/' + e.target.value)}>
          <option value="" disabled>Demo: open a customer link</option>
          {(ships || []).map(s => <option key={s.awb} value={s.awb}>{s.awb} - {s.reason}</option>)}
        </select>
      </header>
      {alerts && <div className="alerts">
        {!waiting && <p>No chats are waiting for a person.</p>}
        {(attention || []).map(a => (
          <button key={a.id} onClick={() => { setSel(a); setAlerts(false) }}>
            <span><b>{a.name || a.awb}</b><small>{a.awb} · {a.brand}</small></span>
            <span>{a.asked && <i className="dispute">Asked for a person</i>}<small>waiting {a.minutes < 60 ? `${a.minutes} min` : `${Math.floor(a.minutes / 60)} h`}</small></span>
          </button>
        ))}
        {waiting > 50 && <p>Showing 50 of {waiting}.</p>}
      </div>}
      <div className="cards">
        {m && [['Contacted', m.contacted], ['Replied', m.replied], ['Confirmed', m.confirmed], ['Rebooked or prepaid', `${m.booked} (${m.rescued_pct}%)`],
          ['Waiting for desk', m.waiting], ['Opted out', m.opted_out], ['Avg time to rebook', m.avg_minutes + ' min'],
          ['AI cost per rescue', m.cost_per_rescue_inr == null ? 'No rescue yet' : '₹' + m.cost_per_rescue_inr], ['Handled without AI', m.no_llm_pct + '%']]
          .map(([k, v]) => <div key={k}><small>{k}</small><b>{v}</b></div>)}
      </div>
      <main>
        <aside>
          <input value={q} placeholder="Search AWB" onChange={e => setQ(e.target.value)} />
          <select value={reason} onChange={e => setReason(e.target.value)}>
            {['', 'CUSTOMER_NOT_REACHABLE', 'ADDRESS_ISSUE', 'COD_NOT_READY', 'CUSTOMER_REFUSED', 'FUTURE_DELIVERY_REQUESTED']
              .map(r => <option key={r} value={r}>{r ? r.replaceAll('_', ' ').toLowerCase() : 'All reasons'}</option>)}
          </select>
          <select value={filter} onChange={e => setFilter(e.target.value)}>
            {['', 'HUMAN', 'COLLECTING', 'CONFIRMING', 'RESOLVED', 'CLOSED', 'OPTED_OUT'].map(s => <option key={s} value={s}>{s || 'All conversations'}</option>)}
          </select>
          <select value={disputed} onChange={e => setDisputed(e.target.value)}>
            <option value="">All attempts</option>
            <option value="yes">Disputed attempts</option>
          </select>
          {(list || []).map(c => (
            <button key={c.id} className={'item' + (c.id === sel?.id ? ' on' : '')} onClick={() => setSel(c)}>
              <span>{c.awb}<small>{c.name} · {c.brand} · ₹{c.cod} · attempt {c.attempt}</small>{c.disputed && <i className="dispute">Disputed attempt</i>}</span><em className={'tag ' + c.state}>{{ HUMAN: 'Needs desk', COLLECTING: 'Chatting', CONFIRMING: 'Confirming', RESOLVED: 'Resolved', CLOSED: 'Closed', OPTED_OUT: 'Opted out' }[c.state]}</em>
            </button>
          ))}
        </aside>
        {!sel ? <p className="empty">Select a conversation</p> : <>
          <section>
            <div className="bar"><b>{current.awb}</b>
              <button disabled={current.state === 'HUMAN' || current.state === 'OPTED_OUT'}
                onClick={() => api(`/ops/conversations/${sel.id}/takeover`, {}, key)}>Take over</button>
              <button disabled={current.state !== 'HUMAN'}
                onClick={() => api(`/ops/conversations/${sel.id}/resume`, {}, key)}>Return to agent</button>
              <button disabled={current.state === 'CLOSED' || current.state === 'OPTED_OUT'}
                onClick={() => api(`/ops/conversations/${sel.id}/close`, {}, key)}>Close chat</button>
            </div>
            {(current.remark || current.disputed) && <div className="remark">
              <span>Courier remark: {current.remark || 'none'}</span>
              {current.disputed && <><i className="dispute">Disputed attempt</i><span>Customer says no visit or call. Not verified.</span></>}
            </div>}
            <Thread list={d?.messages} mine={['agent', 'human']} />
            <Composer disabled={current.state !== 'HUMAN'} hint={current.state === 'HUMAN' ? 'Reply to customer' : 'Take over to reply'}
              onSend={text => api(`/ops/conversations/${sel.id}/reply`, { text }, key)} />
          </section>
          <ol>
            {(d?.ai || []).map(a => (
              <li key={'ai' + a.id} className="receipt">
                <b>What the AI received</b>
                <small>{a.sent}</small>
                <small>It proposed: {a.result.replaceAll(' null', '')}</small>
              </li>
            ))}
            {(d?.writes || []).map(w => (
              <li key={w.key} className="receipt">
                <b>{w.action}: {w.status}</b>
                <small>{w.payload}</small>
                <small>Idempotency key {w.key}</small>
              </li>
            ))}
            {(d?.timeline || []).map(t => <li key={t.id}><small>{new Date(t.created_at).toLocaleTimeString()}</small>{t.event}</li>)}
          </ol>
        </>}
      </main>
    </div>
  )
}

export default function App() {
  const [hash, set] = useState(location.hash)
  useEffect(() => { window.onhashchange = () => set(location.hash) }, [])
  const awb = hash.match(/^#\/c\/([A-Z0-9]+)$/)?.[1]
  return awb ? <Customer key={awb} awb={awb} /> : <Ops />
}
