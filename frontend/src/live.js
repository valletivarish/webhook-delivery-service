import { useEffect, useState } from 'react'
import { API_URL } from './api.js'

// One EventSource shared by every component that wants live delivery updates.
const listeners = new Set()
let source = null
let connected = false
const statusListeners = new Set()

function connect() {
  if (source) return
  source = new EventSource(API_URL + '/api/stream')
  source.onopen = () => setConnected(true)
  source.onerror = () => setConnected(false) // EventSource reconnects by itself
  source.addEventListener('delivery', (e) => {
    const delivery = JSON.parse(e.data)
    listeners.forEach((fn) => fn(delivery))
  })
}

function setConnected(value) {
  connected = value
  statusListeners.forEach((fn) => fn(value))
}

export function useDeliveryUpdates(onUpdate) {
  useEffect(() => {
    connect()
    listeners.add(onUpdate)
    return () => listeners.delete(onUpdate)
  }, [onUpdate])
}

export function useLiveStatus() {
  const [value, setValue] = useState(connected)
  useEffect(() => {
    connect()
    statusListeners.add(setValue)
    return () => statusListeners.delete(setValue)
  }, [])
  return value
}
