import { useEffect, useState } from 'react'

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
    const run = () => fn().then(d => live && set(d)).catch(() => {})
    run()
    const t = setInterval(run, 3000)
    return () => { live = false; clearInterval(t) }
  }, deps)
  return data
}

const Bubbles = ({ list }) => (
  <div className="msgs">
    {(list || []).map(m => <div key={m.id} className={'b ' + m.sender}>{m.body}</div>)}
  </div>
)

function Composer({ onSend }) {
  const [text, set] = useState('')
  const [busy, setBusy] = useState(false)
  const send = async () => {
    if (!text.trim() || busy) return
    setBusy(true)
    try { await onSend(text); set('') } catch (e) { alert('Failed: ' + e.message) }
    setBusy(false)
  }
  return (
    <div className="row">
      <input value={text} placeholder="Type a message" onChange={e => set(e.target.value)}
        onKeyDown={e => e.key === 'Enter' && send()} />
      <button onClick={send} disabled={busy}>{busy ? '...' : 'Send'}</button>
    </div>
  )
}

function Chat() {
  const ships = usePoll(() => api('/chat/shipments'), [])
  const [id, setId] = useState(null)
  const msgs = usePoll(() => id ? api(`/chat/${id}/messages`) : Promise.resolve([]), [id])
  return (
    <div className="phone">
      <select onChange={async e => setId((await api('/chat/start', { awb: e.target.value })).conversation_id)} defaultValue="">
        <option value="" disabled>Choose a shipment</option>
        {(ships || []).map(s => <option key={s.awb} value={s.awb}>{s.awb} - {s.reason}</option>)}
      </select>
      <Bubbles list={msgs} />
      {id && <Composer onSend={text => api(`/chat/${id}/messages`, { text })} />}
    </div>
  )
}

function Ops() {
  const [key] = useState(() => prompt('Ops password') || '')
  const [state, setState] = useState('')
  const [id, setId] = useState(null)
  const list = usePoll(() => api('/ops/conversations?state=' + state, null, key), [state])
  const m = usePoll(() => api('/ops/metrics', null, key), [])
  const d = usePoll(() => id ? api('/ops/conversations/' + id, null, key) : Promise.resolve(null), [id])
  return (
    <div>
      {m && <div className="cards">
        {[['Contacted', m.contacted], ['Resolved', m.resolved], ['Rescued %', m.rescued_pct], ['Avg minutes', m.avg_minutes]]
          .map(([k, v]) => <div key={k}><b>{v}</b>{k}</div>)}
      </div>}
      <div className="ops">
        <div>
          <select value={state} onChange={e => setState(e.target.value)}>
            {['', 'COLLECTING', 'CONFIRMING', 'RESOLVED', 'HUMAN', 'CLOSED', 'OPTED_OUT'].map(s => <option key={s} value={s}>{s || 'All'}</option>)}
          </select>
          {(list || []).map(c => <div key={c.id} className={'item' + (c.id === id ? ' on' : '')} onClick={() => setId(c.id)}>{c.awb}<span>{c.state}</span></div>)}
        </div>
        <div>
          {d && <>
            <button onClick={() => api(`/ops/conversations/${id}/takeover`, {}, key)}>Take over</button>
            <Bubbles list={d.messages} />
            <Composer onSend={text => api(`/ops/conversations/${id}/reply`, { text }, key)} />
            <ul>{d.timeline.map(t => <li key={t.id}>{new Date(t.created_at).toLocaleTimeString()} - {t.event}</li>)}</ul>
          </>}
        </div>
      </div>
    </div>
  )
}

export default function App() {
  const [hash, set] = useState(location.hash)
  useEffect(() => { window.onhashchange = () => set(location.hash) }, [])
  return (<><nav><a href="#chat">Customer chat</a><a href="#ops">Ops console</a></nav>{hash === '#ops' ? <Ops /> : <Chat />}</>)
}
