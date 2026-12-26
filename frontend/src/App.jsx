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
        <div key={m.id} className={'bubble ' + (mine.includes(m.sender) ? 'out' : 'in')}>{m.body}</div>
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
  return (
    <div className="phone">
      <header><span className="avatar">D</span><div><b>Dellivery Support</b><small>Delivery assistant</small></div></header>
      {error ? <p className="empty">{error}</p> : <Thread list={shown} mine={['customer']} typing={!!pending} />}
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
  const [sel, setSel] = useState(null)
  const list = usePoll(() => key ? api('/ops/conversations?state=' + filter, null, key) : Promise.resolve([]), [key, filter])
  const m = usePoll(() => key ? api('/ops/metrics', null, key) : Promise.resolve(null), [key])
  const d = usePoll(() => sel ? api('/ops/conversations/' + sel.id, null, key) : Promise.resolve(null), [sel?.id])
  const ships = usePoll(() => key ? api('/chat/shipments', null, key) : Promise.resolve([]), [key])
  if (!key) return <Login onLogin={setKey} />
  const current = (list || []).find(c => c.id === sel?.id) || sel
  return (
    <div className="desk">
      <header>
        <b>Dellivery NDR desk</b>
        <select value="" onChange={e => window.open('#/c/' + e.target.value)}>
          <option value="" disabled>Demo: open a customer link</option>
          {(ships || []).map(s => <option key={s.awb} value={s.awb}>{s.awb} - {s.reason}</option>)}
        </select>
      </header>
      <div className="cards">
        {m && [['Contacted', m.contacted], ['Resolved', m.resolved], ['Rescued', m.rescued_pct + '%'], ['Avg time to resolve', m.avg_minutes + ' min']]
          .map(([k, v]) => <div key={k}><small>{k}</small><b>{v}</b></div>)}
      </div>
      <main>
        <aside>
          <select value={filter} onChange={e => setFilter(e.target.value)}>
            {['', 'HUMAN', 'COLLECTING', 'CONFIRMING', 'RESOLVED', 'CLOSED', 'OPTED_OUT'].map(s => <option key={s} value={s}>{s || 'All conversations'}</option>)}
          </select>
          {(list || []).map(c => (
            <button key={c.id} className={'item' + (c.id === sel?.id ? ' on' : '')} onClick={() => setSel(c)}>
              <span>{c.awb}</span><em className={'tag ' + c.state}>{c.state}</em>
            </button>
          ))}
        </aside>
        {!sel ? <p className="empty">Select a conversation</p> : <>
          <section>
            <div className="bar"><b>{current.awb}</b>
              <button disabled={current.state === 'HUMAN' || current.state === 'OPTED_OUT'}
                onClick={() => api(`/ops/conversations/${sel.id}/takeover`, {}, key)}>Take over</button>
            </div>
            <Thread list={d?.messages} mine={['agent', 'human']} />
            <Composer disabled={current.state !== 'HUMAN'} hint={current.state === 'HUMAN' ? 'Reply to customer' : 'Take over to reply'}
              onSend={text => api(`/ops/conversations/${sel.id}/reply`, { text }, key)} />
          </section>
          <ol>{(d?.timeline || []).map(t => <li key={t.id}><small>{new Date(t.created_at).toLocaleTimeString()}</small>{t.event}</li>)}</ol>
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
