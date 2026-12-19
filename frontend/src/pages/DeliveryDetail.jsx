import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api.js'
import { useDeliveryUpdates } from '../live.js'
import { timeAgo } from '../format.js'
import { ErrorNote, StatusBadge } from '../App.jsx'

export default function DeliveryDetail() {
  const { id } = useParams()
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const load = useCallback(() => {
    api.delivery(id).then(setDetail).catch((e) => setError(e.message))
  }, [id])
  useEffect(load, [load])

  const onUpdate = useCallback((d) => { if (d.id === id) load() }, [id, load])
  useDeliveryUpdates(onUpdate)

  async function replay() {
    setBusy(true)
    try {
      await api.replay(id)
      load()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (!detail) return <ErrorNote error={error} />
  const d = detail.delivery
  return (
    <>
      <p><Link to="/deliveries">&larr; Deliveries</Link></p>
      <div className="title-row">
        <h1 className="mono">{d.eventType}</h1>
        <StatusBadge delivery={d} />
        {d.status !== 'PENDING' && (
          <button className="primary right" onClick={replay} disabled={busy}>Replay</button>
        )}
      </div>
      <ErrorNote error={error} />

      <dl className="facts">
        <dt>Endpoint</dt><dd className="mono">{d.endpointUrl}</dd>
        <dt>Event id</dt><dd className="mono">{d.eventId}</dd>
        <dt>Delivery id</dt><dd className="mono">{d.id}</dd>
        <dt>Attempts</dt><dd>{d.attemptCount}</dd>
        <dt>Next attempt</dt><dd>{d.status === 'PENDING' ? timeAgo(d.nextAttemptAt) : '-'}</dd>
        <dt>Created</dt><dd>{new Date(d.createdAt).toLocaleString()}</dd>
      </dl>

      <h2>Attempts</h2>
      <div className="table-wrap">
      <table>
        <thead><tr><th>#</th><th>When</th><th>Result</th><th>Took</th><th>Response</th></tr></thead>
        <tbody>
          {detail.attempts.map((a, i) => (
            <tr key={a.id}>
              <td>{i + 1}</td>
              <td>{new Date(a.attemptedAt).toLocaleTimeString()}</td>
              <td className={a.statusCode >= 200 && a.statusCode < 300 ? 'good' : 'bad'}>
                {a.statusCode ? 'HTTP ' + a.statusCode : a.error}
              </td>
              <td>{a.durationMs} ms</td>
              <td className="truncate mono">{a.responseBody || ''}</td>
            </tr>
          ))}
          {detail.attempts.length === 0 && <tr><td colSpan="5" className="muted empty">Not attempted yet.</td></tr>}
        </tbody>
      </table>
      </div>

      <h2>Payload</h2>
      <pre className="code">{JSON.stringify(detail.payload, null, 2)}</pre>
    </>
  )
}
