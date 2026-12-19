export function timeAgo(iso) {
  if (!iso) return '-'
  const seconds = Math.round((Date.now() - new Date(iso).getTime()) / 1000)
  if (seconds < 0) return 'in ' + duration(-seconds)
  if (seconds < 5) return 'just now'
  return duration(seconds) + ' ago'
}

export function duration(seconds) {
  if (seconds < 60) return `${seconds}s`
  if (seconds < 3600) return `${Math.round(seconds / 60)}m`
  if (seconds < 86400) return `${Math.round(seconds / 3600)}h`
  return `${Math.round(seconds / 86400)}d`
}

export function shortId(id) {
  return id ? id.slice(0, 8) : ''
}
