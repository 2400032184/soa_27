// Auth Service client (via API Gateway → /user/**)

import api from '../api/client'

function decodeJwtUser(token) {
  try {
    const part = token.split('.')[1]
    if (!part) return null
    const json = atob(part.replace(/-/g, '+').replace(/_/g, '/'))
    const claims = JSON.parse(json)
    let role = claims.role || claims.authorities?.[0] || claims.scope || ''
    if (typeof role === 'object') role = role.authority || ''
    role = String(role).replace(/^ROLE_/, '').toUpperCase()
    return {
      id: claims.id ?? claims.uid ?? claims.userId ?? claims.sub,
      name: claims.name || claims.fullName || claims.sub,
      email: claims.email || (String(claims.sub || '').includes('@') ? claims.sub : ''),
      role,
    }
  } catch {
    return null
  }
}

function normalizeAuth(data, fallbackIdentifier = '') {
  const body = data && typeof data === 'object' ? data : {}
  const token = typeof data === 'string'
    ? data
    : body.token || body.accessToken || body.jwt || body.id_token
  const tokenUser = token ? decodeJwtUser(token) : null
  const source = body.user || body.profile || {}
  let role = source.role || body.role || tokenUser?.role || ''
  if (typeof role === 'object') role = role.authority || ''
  const user = {
    ...tokenUser,
    ...source,
    id: source.id ?? body.id ?? body.userId ?? tokenUser?.id ?? null,
    name: source.name || source.fullName || source.username || body.name || body.fullName || body.username || tokenUser?.name || fallbackIdentifier,
    email: source.email || body.email || tokenUser?.email || (fallbackIdentifier.includes('@') ? fallbackIdentifier : ''),
    role: String(role).replace(/^ROLE_/, '').toUpperCase(),
  }

  if (!token || !['USER', 'ADMIN', 'STAFF'].includes(user.role)) {
    throw new Error('The server returned an invalid sign-in response. Please contact support.')
  }

  return { token, user }
}

export function login(identifier, password) {
  const normalizedIdentifier = String(identifier || '').trim()
  return api.post('/user/login', { username: normalizedIdentifier, password })
    .then((res) => normalizeAuth(res.data, normalizedIdentifier))
}

export function register({ name, username, email, password }) {
  return api.post('/user/signup', {
    name,
    username,
    email,
    password,
    role: 'USER',
  }).then((res) => res.data)
}

export function setupAdmin({ name, username, email, password, setupKey }) {
  return api.post(
    '/user/setup-admin',
    { name, username, email, password },
    { headers: { 'X-SETUP-KEY': setupKey } },
  )
    .then((res) => res.data)
}