import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useDeliveryUpdates } from '../live.js'
import { timeAgo } from '../format.js'
import { ErrorNote, StatusBadge } from '../App.jsx'

export default function Overview() {
  const [stats, setStats] = useState(null)
  const [feed, setFeed] = useState([])
  const [error, setError] = useState(null)

  const load = useCallback(() => {
    api.stats().then(setStats).catch((e) => setError(e.message))
  }, [])

  useEffect(load, [load])

  const onUpdate = useCallback((d) => {
    setFeed((items) => [{ ...d, seenAt: Date.now() }, ...items].slice(0, 15))
    load()
  }, [load])
  useDeliveryUpdates(onUpdate)

  const s = stats?.byStatus || {}
  const rate = stats?.successRateLast24h
  return (
    <>
      <h1>Overview</h1>
      <ErrorNote error={error} />
      <div className="tiles">
        <Tile label="Pending" value={s.PENDING ?? '-'} />
        <Tile label="Succeeded" value={s.SUCCEEDED ?? '-'} />
        <Tile label="Dead" value={s.DEAD ?? '-'} tone={s.DEAD > 0 ? 'bad' : ''} />
        <Tile label="Events, last 24h" value={stats?.eventsLast24h ?? '-'} />
        <Tile label="Attempt success, 24h" value={rate == null ? '-' : (rate * 100).toFixed(1) + '%'} />
        <Tile label="Avg response, 24h" value={stats?.avgDurationMsLast24h == null ? '-' : Math.round(stats.avgDurationMsLast24h) + ' ms'} />
      </div>

      <h2>Live activity</h2>
      {feed.length === 0 ? (
        <p className="muted">Nothing yet. <Link to="/send">Send an event</Link> and watch it arrive here.</p>
      ) : (
        <ul className="feed">
          {feed.map((d) => (
            <li key={d.id + d.seenAt}>
              <StatusBadge delivery={d} />
              <Link to={`/deliveries/${d.id}`} className="mono">{d.eventType}</Link>
              <span className="muted truncate">{d.endpointUrl}</span>
              <span className="muted">{d.lastStatusCode ? 'HTTP ' + d.lastStatusCode : d.lastError || ''}</span>
              <span className="muted right">{timeAgo(d.updatedAt)}</span>
            </li>
          ))}
        </ul>
      )}
    </>
  )
}

function Tile({ label, value, tone = '' }) {
  return (
    <div className={'tile ' + tone}>
      <div className="tile-value">{value}</div>
      <div className="tile-label">{label}</div>
    </div>
  )
}
