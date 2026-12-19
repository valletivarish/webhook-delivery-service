export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8081'

async function request(path, options = {}) {
  const res = await fetch(API_URL + path, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...options.headers },
  })
  if (res.status === 204) return null
  const body = await res.json().catch(() => null)
  if (!res.ok) {
    throw new Error(body?.detail || `Request failed with ${res.status}`)
  }
  return body
}

export const api = {
  stats: () => request('/api/stats'),
  deliveries: (params) => request('/api/deliveries?' + new URLSearchParams(clean(params))),
  delivery: (id) => request(`/api/deliveries/${id}`),
  replay: (id) => request(`/api/deliveries/${id}/replay`, { method: 'POST' }),
  endpoints: () => request('/api/endpoints'),
  createEndpoint: (body) => request('/api/endpoints', { method: 'POST', body: JSON.stringify(body) }),
  setActive: (id, active) => request(`/api/endpoints/${id}`, { method: 'PATCH', body: JSON.stringify({ active }) }),
  rotateSecret: (id) => request(`/api/endpoints/${id}/rotate-secret`, { method: 'POST' }),
  replayDead: (id) => request(`/api/endpoints/${id}/replay-dead`, { method: 'POST' }),
  deleteEndpoint: (id) => request(`/api/endpoints/${id}`, { method: 'DELETE' }),
  sendEvent: (body, idempotencyKey) =>
    fetch(API_URL + '/api/events', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...(idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}) },
      body: JSON.stringify(body),
    }).then(async (res) => ({ status: res.status, body: await res.json() })),
}

function clean(params) {
  return Object.fromEntries(Object.entries(params).filter(([, v]) => v !== '' && v != null))
}
