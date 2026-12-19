import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { ErrorNote } from '../App.jsx'

const SAMPLE = JSON.stringify({ orderId: 1042, customerId: 'c_381', total: 1499.0, currency: 'INR' }, null, 2)

export default function SendEvent() {
  const [type, setType] = useState('order.created')
  const [data, setData] = useState(SAMPLE)
  const [key, setKey] = useState('')
  const [result, setResult] = useState(null)
  const [error, setError] = useState(null)

  async function send(e) {
    e.preventDefault()
    setError(null)
    let parsed
    try {
      parsed = JSON.parse(data)
    } catch {
      setError('Payload is not valid JSON.')
      return
    }
    try {
      setResult(await api.sendEvent({ type, data: parsed }, key.trim()))
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <>
      <h1>Send event</h1>
      <p className="muted">
        This is the call your application makes. Send the same idempotency key twice and the second
        request returns the first event instead of creating a new one.
      </p>
      <form className="panel" onSubmit={send}>
        <div className="row">
          <label>
            Event type
            <input required value={type} onChange={(e) => setType(e.target.value)} />
          </label>
          <label>
            Idempotency key
            <span className="with-button">
              <input value={key} onChange={(e) => setKey(e.target.value)} placeholder="optional" />
              <button type="button" onClick={() => setKey(crypto.randomUUID())}>New</button>
            </span>
          </label>
        </div>
        <label>
          Payload (JSON)
          <textarea rows="10" className="mono" value={data} onChange={(e) => setData(e.target.value)} />
        </label>
        <button className="primary" type="submit">Send</button>
      </form>
      <ErrorNote error={error} />
      {result && (
        <div className="panel">
          <p>
            <strong>{result.status === 202 ? '202 Accepted' : result.status === 200 ? '200 OK (duplicate key, nothing new created)' : result.status}</strong>
          </p>
          <pre className="code">{JSON.stringify(result.body, null, 2)}</pre>
          <p><Link to="/deliveries">See deliveries</Link></p>
        </div>
      )}
    </>
  )
}
