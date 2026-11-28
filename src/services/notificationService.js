// Notification Service client (via API Gateway → /notifications/**)

import api from '../api/client'

function toArray(data) {
  if (Array.isArray(data)) return data
  return data?.content || data?.data || []
}

export function myNotifications(userId) {
  return api.get('/notifications/my').then((res) => toArray(res.data))
}

export function unreadCount(userId) {
  return api.get('/notifications/my/unread').then((res) => toArray(res.data).length)
}

export function markRead(id) {
  return api.put(`/notifications/${id}/read`).then((res) => res.data)
}

export function markAllRead(userId) {
  return api.put('/notifications/read-all').then((res) => res.data)
}