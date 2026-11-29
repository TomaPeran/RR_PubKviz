const BASE = '/api'

/** Greška s backenda; `fieldErrors` je npr. { email: 'E-mail je već registriran' }. */
export class ApiError extends Error {
  constructor(status, fieldErrors = {}) {
    super(`HTTP ${status}`)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

async function request(path, options) {
  const res = await fetch(`${BASE}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (!res.ok) {
    const body = await res.json().catch(() => ({}))
    throw new ApiError(res.status, body.errors ?? {})
  }
  return res.json()
}

export const getItems = () => request('/items')
export const createItem = (name) =>
  request('/items', { method: 'POST', body: JSON.stringify({ name }) })

export const register = (data) =>
  request('/auth/register', { method: 'POST', body: JSON.stringify(data) })
