// Central axios instance.
//
// - Base URL defaults to '' so requests go through the Vite dev-server
//   proxy (see vite.config.js) straight to the Spring Cloud API Gateway.
//   Override with VITE_API_URL for production builds if needed.
// - Attaches the JWT from localStorage on every request.
import axios from 'axios'

export const API_BASE = import.meta.env.VITE_API_URL
  || (import.meta.env.DEV ? 'http://127.0.0.1:8890' : '')

const api = axios.create({
  baseURL: API_BASE,
  headers: { 'Content-Type': 'application/json' },
  timeout: 8000,
})

api.interceptors.request.use((config) => {
  try {
    const raw = localStorage.getItem('resolvenow_auth')
    if (raw) {
      const { token } = JSON.parse(raw)
      if (token) config.headers.Authorization = `Bearer ${token}`
    }
  } catch {
    /* ignore malformed auth cache */
  }
  return config
})

api.interceptors.response.use(
  (res) => res,
  (err) => {
    // Invalid/expired token → clear session and send user to login
    const requestUrl = String(err?.config?.url || '')
    const isPublicAuthRequest = ['/user/login', '/user/signup', '/user/setup-admin']
      .some((path) => requestUrl.startsWith(path))
    if (err?.response?.status === 401 && !isPublicAuthRequest) {
      try {
        localStorage.removeItem('resolvenow_auth')
      } catch {
        /* ignore */
      }
      if (window.location.pathname !== '/') {
        window.location.assign('/')
      }
    }
    return Promise.reject(err)
  },
)

/**
 * True when the backend appears unreachable:
 *  - no response at all (network error / DNS), or
 *  - a 5xx whose body is not JSON (e.g. the Vite proxy's plain-text
 *    "cannot proxy" 500 when the gateway is offline).
 * Genuine application errors (4xx, or JSON 5xx from Spring) return false.
 */
export function looksLikeBackendDown(err) {
  if (!err || !err.response) return true
  const status = err.response.status
  if (status < 500) return false
  const ct = String(err.response.headers?.['content-type'] || '')
  return !ct.includes('json')
}

/** Human-friendly message out of an axios/backend error. */
export function apiError(err) {
  if (err?.response) {
    const d = err.response.data
    const requestUrl = String(err?.config?.url || '')
    const backendMessage = typeof d === 'string' ? d.trim() : d?.message || d?.error
    if (
      err.response.status === 401 &&
      requestUrl.startsWith('/user/login') &&
      (!backendMessage || /^(unauthorized|bad credentials|invalid credentials)\.?$/i.test(String(backendMessage)))
    ) {
      return 'Invalid username/email or password.'
    }
    if (err.response.status === 403 && requestUrl.startsWith('/user/login')) {
      return 'The auth service blocked this sign-in request. Restart it with POST /user/login permitted, then try again.'
    }
    if (err.response.status === 401 && requestUrl.startsWith('/user/setup-admin')) {
      return 'The API Gateway blocked administrator setup before key validation. Restart it with /user/setup-admin exempted from JWT checks.'
    }
    if (
      err.response.status === 409 &&
      ['/user/signup', '/user/create-staff'].some((path) => requestUrl.startsWith(path)) &&
      (!backendMessage || /^(conflict|duplicate key|already exists)\.?$/i.test(String(backendMessage)))
    ) {
      return 'That username or email is already registered.'
    }
    if (typeof d === 'string' && d.trim()) return d.length > 200 ? `Request failed (${err.response.status})` : d
    if (backendMessage) return backendMessage
    return `Request failed (${err.response.status})`
  }
  if (err?.code === 'ECONNABORTED') return 'The request timed out. Check the API Gateway and try again.'
  if (err?.request || err?.message === 'Network Error') {
    return 'Could not reach the API Gateway. Check your connection and that the gateway is running.'
  }
  return err?.message || 'The request could not be completed.'
}

export default api