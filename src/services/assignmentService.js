// Assignment Service client (via API Gateway → /assignments/**)

import api from '../api/client'

function toArray(data) {
  if (Array.isArray(data)) return data
  return data?.content || data?.data || []
}

function normalizeAssignment(a) {
  if (!a) return a
  const out = { ...a }
  out.status = String(out.status || 'ASSIGNED').toUpperCase()
  if (!out.complaint && out.complaintId) {
    // Real backend may embed the complaint; if not, pages fetch it separately.
    out.complaint = null
  }
  return out
}

export function assignComplaint(actorName, payload) {
  return api.post('/assignments', payload).then((res) => normalizeAssignment(res.data))
}

export function assignmentForComplaint(complaintId) {
  return api.get(`/assignments/complaint/${complaintId}`).then((res) => {
    const d = res.data
    const first = Array.isArray(d) ? d[0] : d
    return first ? normalizeAssignment(first) : null
  })
}

export function staffAssignments(staffId) {
  return api.get('/assignments/my').then((res) => toArray(res.data).map(normalizeAssignment))
}

export function updateStatus(actorName, { assignmentId, status, resolutionNote, resolutionProofUrl }) {
  return api.put(`/assignments/${assignmentId}/status`, null, {
    params: {
      status,
      resolutionNote: resolutionNote || '',
      resolutionProofUrl: resolutionProofUrl || '',
    },
  }).then((res) => normalizeAssignment(res.data))
}

export function submitResolution({ assignmentId, resolutionNote, file }) {
  const form = new FormData()
  form.append('resolutionNote', resolutionNote)
  form.append('file', file)
  return api.post(`/assignments/${assignmentId}/resolution`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  }).then((res) => normalizeAssignment(res.data))
}

export function verifyResolution({ assignmentId, approved, reason }) {
  return api.put(`/assignments/${assignmentId}/verify`, null, {
    params: { approved, reason: reason || '' },
  }).then((res) => normalizeAssignment(res.data))
}

export function resolutionEvidenceBlob(assignmentId) {
  return api.get(`/assignments/${assignmentId}/evidence/resolution`, {
    responseType: 'blob',
  }).then((res) => URL.createObjectURL(res.data))
}