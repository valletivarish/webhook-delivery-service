import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useDeliveryUpdates } from '../live.js'
import { shortId, timeAgo } from '../format.js'
import { ErrorNote, StatusBadge } from '../App.jsx'

const PAGE_SIZE = 25

export default function Deliveries() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const endpointId = params.get('endpointId') || ''
  const page = Number(params.get('page') || 0)

  const [data, setData] = useState({ items: [], total: 0 })
  const [endpoints, setEndpoints] = useState([])
  const [error, setError] = useState(null)
  const navigate = useNavigate()

  useEffect(() => {
    api.endpoints().then(setEndpoints).catch(() => {})
  }, [])

  useEffect(() => {
    api.deliveries({ status, endpointId, page, size: PAGE_SIZE })
      .then((d) => { setData(d); setError(null) })
      .catch((e) => setError(e.message))
  }, [status, endpointId, page])

  // Update rows in place; new deliveries only appear on the first page of an unfiltered view.
  const onUpdate = useCallback((d) => {
    setData((current) => {
      const index = current.items.findIndex((x) => x.id === d.id)
      if (index >= 0) {
        const items = [...current.items]
        items[index] = d
        return { ...current, items }
      }
      if (page === 0 && !status && (!endpointId || endpointId === d.endpointId)) {
        return { ...current, items: [d, ...current.items].slice(0, PAGE_SIZE), total: current.total + 1 }
      }
      return current
    })
  }, [page, status, endpointId])
  useDeliveryUpdates(onUpdate)

  function setFilter(key, value) {
    const next = new URLSearchParams(params)
    value ? next.set(key, value) : next.delete(key)
    next.delete('page')
    setParams(next)
  }

  const lastPage = Math.max(0, Math.ceil(data.total / PAGE_SIZE) - 1)
  return (
    <>
      <h1>Deliveries</h1>
      <div className="filters">
        <select value={status} onChange={(e) => setFilter('status', e.target.value)}>
          <option value="">All statuses</option>
          <option value="PENDING">Pending / retrying</option>
          <option value="SUCCEEDED">Succeeded</option>
          <option value="DEAD">Dead</option>
        </select>
        <select value={endpointId} onChange={(e) => setFilter('endpointId', e.target.value)}>
          <option value="">All endpoints</option>
          {endpoints.map((ep) => <option key={ep.id} value={ep.id}>{ep.url}</option>)}
        </select>
        <span className="muted right">{data.total} total</span>
      </div>
      <ErrorNote error={error} />
      <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Status</th><th>Event</th><th>Endpoint</th><th>Attempts</th><th>Last result</th><th>Next try</th><th>Created</th>
          </tr>
        </thead>
        <tbody>
          {data.items.map((d) => (
            <tr key={d.id} className="clickable" onClick={() => navigate(`/deliveries/${d.id}`)}>
              <td><StatusBadge delivery={d} /></td>
              <td><span className="mono">{d.eventType}</span> <span className="muted mono">{shortId(d.eventId)}</span></td>
              <td className="truncate">{d.endpointUrl}</td>
              <td>{d.attemptCount}</td>
              <td className="truncate">{d.lastError || (d.lastStatusCode ? 'HTTP ' + d.lastStatusCode : '-')}</td>
              <td>{d.status === 'PENDING' ? timeAgo(d.nextAttemptAt) : '-'}</td>
              <td>{timeAgo(d.createdAt)}</td>
            </tr>
          ))}
          {data.items.length === 0 && (
            <tr><td colSpan="7" className="muted empty">No deliveries match.</td></tr>
          )}
        </tbody>
      </table>
      </div>
      <div className="pager">
        <button disabled={page === 0} onClick={() => setFilter('page', String(page - 1))}>Previous</button>
        <span className="muted">Page {page + 1} of {lastPage + 1}</span>
        <button disabled={page >= lastPage} onClick={() => setFilter('page', String(page + 1))}>Next</button>
      </div>
    </>
  )
}
