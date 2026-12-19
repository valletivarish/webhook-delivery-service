import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, API_URL } from '../api.js'
import { ErrorNote } from '../App.jsx'

const DEMO_MODES = [
  ['ok', 'always 200'],
  ['flaky', '50% 503'],
  ['fail', 'always 500'],
  ['slow', 'times out'],
]

export default function Endpoints() {
  const [endpoints, setEndpoints] = useState([])
  const [form, setForm] = useState({ url: '', description: '', eventTypes: '' })
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  const load = () => api.endpoints().then(setEndpoints).catch((e) => setError(e.message))
  useEffect(() => { load() }, [])

  async function run(action, message) {
    setError(null)
    setNotice(null)
    try {
      const result = await action()
      if (message) setNotice(typeof message === 'function' ? message(result) : message)
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  function create(e) {
    e.preventDefault()
    run(() => api.createEndpoint(form), 'Endpoint added.').then(() =>
      setForm({ url: '', description: '', eventTypes: '' }))
  }

  return (
    <>
      <h1>Endpoints</h1>
      <form className="panel" onSubmit={create}>
        <h2>Add endpoint</h2>
        <label>
          URL
          <input required value={form.url} onChange={(e) => setForm({ ...form, url: e.target.value })}
            placeholder="https://example.com/webhooks" />
        </label>
        <div className="hint">
          Try the built-in test receiver:{' '}
          {DEMO_MODES.map(([mode, label]) => (
            <button type="button" key={mode} className="link"
              onClick={() => setForm({ ...form, url: `${API_URL}/demo/receiver/${mode}`, description: `Demo receiver (${label})` })}>
              {mode}
            </button>
          ))}
        </div>
        <div className="row">
          <label>
            Description
            <input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </label>
          <label>
            Event types
            <input value={form.eventTypes} onChange={(e) => setForm({ ...form, eventTypes: e.target.value })}
              placeholder="order.created,order.paid (empty = all)" />
          </label>
        </div>
        <button className="primary" type="submit">Add endpoint</button>
      </form>

      <ErrorNote error={error} />
      {notice && <p className="notice">{notice}</p>}

      {endpoints.map((ep) => (
        <div key={ep.id} className={'panel endpoint' + (ep.active ? '' : ' paused')}>
          <div className="title-row">
            <span className="mono strong truncate">{ep.url}</span>
            {!ep.active && <span className="badge pending">Paused</span>}
          </div>
          {ep.description && <p className="muted">{ep.description}</p>}
          <dl className="facts">
            <dt>Events</dt><dd className="mono">{ep.eventTypes === '*' ? 'all' : ep.eventTypes}</dd>
            <dt>Signing secret</dt><dd><Secret value={ep.secret} /></dd>
          </dl>
          <div className="actions">
            <Link to={`/deliveries?endpointId=${ep.id}`}>Deliveries</Link>
            <button onClick={() => run(() => api.setActive(ep.id, !ep.active))}>{ep.active ? 'Pause' : 'Resume'}</button>
            <button onClick={() => run(() => api.replayDead(ep.id), (r) => `Replaying ${r.replayed} dead deliveries.`)}>Replay dead</button>
            <button onClick={() => confirm('Rotate the secret? The receiver will need the new one.') &&
              run(() => api.rotateSecret(ep.id), 'Secret rotated.')}>Rotate secret</button>
            <button className="danger" onClick={() => confirm('Delete this endpoint and its delivery history?') &&
              run(() => api.deleteEndpoint(ep.id), 'Endpoint deleted.')}>Delete</button>
          </div>
        </div>
      ))}
      {endpoints.length === 0 && <p className="muted">No endpoints yet.</p>}
    </>
  )
}

function Secret({ value }) {
  const [shown, setShown] = useState(false)
  return (
    <span className="secret">
      <span className="mono">{shown ? value : value.slice(0, 10) + '•'.repeat(12)}</span>
      <button className="link" onClick={() => setShown(!shown)}>{shown ? 'hide' : 'show'}</button>
      <button className="link" onClick={() => navigator.clipboard.writeText(value)}>copy</button>
    </span>
  )
}
