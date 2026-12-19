import { NavLink, Route, Routes } from 'react-router-dom'
import { useLiveStatus } from './live.js'
import Overview from './pages/Overview.jsx'
import Deliveries from './pages/Deliveries.jsx'
import DeliveryDetail from './pages/DeliveryDetail.jsx'
import Endpoints from './pages/Endpoints.jsx'
import SendEvent from './pages/SendEvent.jsx'

export default function App() {
  const live = useLiveStatus()
  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand">webhooks</div>
        <nav>
          <NavLink to="/" end>Overview</NavLink>
          <NavLink to="/deliveries">Deliveries</NavLink>
          <NavLink to="/endpoints">Endpoints</NavLink>
          <NavLink to="/send">Send event</NavLink>
        </nav>
        <div className="live" title={live ? 'Receiving live updates' : 'Reconnecting...'}>
          <span className={'dot ' + (live ? 'ok' : 'off')} />
          {live ? 'Live' : 'Offline'}
        </div>
      </aside>
      <main className="content">
        <Routes>
          <Route path="/" element={<Overview />} />
          <Route path="/deliveries" element={<Deliveries />} />
          <Route path="/deliveries/:id" element={<DeliveryDetail />} />
          <Route path="/endpoints" element={<Endpoints />} />
          <Route path="/send" element={<SendEvent />} />
        </Routes>
      </main>
    </div>
  )
}

export function StatusBadge({ delivery }) {
  const { status, attemptCount } = delivery
  if (status === 'PENDING' && attemptCount > 0) {
    return <span className="badge retrying">Retrying</span>
  }
  return <span className={'badge ' + status.toLowerCase()}>{status.charAt(0) + status.slice(1).toLowerCase()}</span>
}

export function ErrorNote({ error }) {
  return error ? <p className="error">{error}</p> : null
}
