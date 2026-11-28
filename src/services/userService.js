// User management client (Admin) — via API Gateway

import api from '../api/client'

function toArray(data) {
  if (Array.isArray(data)) return data
  return data?.content || data?.data || []
}

export function listUsers(role) {
  const path = role === 'STAFF' ? '/user/staff' : '/user'
  return api.get(path).then((res) => toArray(res.data))
}

export function createStaff(payload) {
  return api.post('/user/create-staff', payload).then((res) => res.data)
}

export function deleteAccount(id) {
  return api.delete(`/user/${id}`).then((res) => res.data)
}

export function profile() {
  return api.get('/user/me').then((res) => res.data)
}

export function updateProfile(payload) {
  return api.put('/user/me', payload).then((res) => res.data)
}