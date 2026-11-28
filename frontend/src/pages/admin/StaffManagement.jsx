// ADMIN: view all users and provision new STAFF accounts.

import { useEffect, useState } from 'react'
import * as userService from '../../services/userService'
import { apiError } from '../../api/client'
import { useToast } from '../../context/ToastContext'
import { emitDataChanged } from '../../utils/events'
import { RoleBadge, DeptBadge } from '../../components/badges'
import { EmptyState, Modal, Spinner } from '../../components/ui'
import { IconPlus, IconUsers } from '../../components/icons'
import { DEPARTMENTS } from '../../constants'
import { initials } from '../../utils/format'

const EMPTY = { name: '', username: '', email: '', password: '', department: 'GENERAL' }
const accountName = (name, fallback) => String(name || '').trim() || fallback

export default function StaffManagement() {
  const toast = useToast()
  const [users, setUsers] = useState(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [form, setForm] = useState(EMPTY)
  const [error, setError] = useState('')
  const [loadError, setLoadError] = useState('')
  const [busy, setBusy] = useState(false)
  const [selectionRole, setSelectionRole] = useState(null)
  const [selectedIds, setSelectedIds] = useState([])
  const [deleting, setDeleting] = useState(false)

  const load = () =>
    userService
      .listUsers()
      .then((results) => {
        setUsers(results)
        setLoadError('')
      })
      .catch((err) => {
        setUsers([])
        setLoadError(apiError(err))
      })

  useEffect(() => {
    load()
  }, [])

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  const toggleDeleteMode = (role) => {
    setSelectionRole((current) => current === role ? null : role)
    setSelectedIds([])
  }

  const toggleSelected = (id) => {
    setSelectedIds((current) => current.includes(id)
      ? current.filter((selectedId) => selectedId !== id)
      : [...current, id])
  }

  const deleteSelected = async (role) => {
    const selected = users.filter((account) => account.role === role && selectedIds.includes(account.id))
    if (!selected.length) return

    const accountType = role === 'STAFF' ? 'staff account(s)' : 'user account(s)'
    const confirmed = window.confirm(
      `Permanently delete ${selected.length} selected ${accountType}? Login access will be removed; complaint and assignment records remain. Reassign open staff work first.`
    )
    if (!confirmed) return

    setDeleting(true)
    try {
      const results = await Promise.allSettled(selected.map((account) => userService.deleteAccount(account.id)))
      const failed = results.filter((result) => result.status === 'rejected')
      const deletedIds = selected
        .filter((_, index) => results[index].status === 'fulfilled')
        .map((account) => account.id)
      setSelectedIds((current) => current.filter((id) => !deletedIds.includes(id)))
      if (deletedIds.length) emitDataChanged()
      await load()

      if (failed.length) {
        const detail = apiError(failed[0].reason)
        toast.push(`${deletedIds.length} ${accountType} deleted; ${failed.length} failed. ${detail}`, 'error')
      } else {
        toast.push(`${deletedIds.length} ${accountType} deleted.`, 'success')
      }
    } finally {
      setDeleting(false)
    }
  }

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    if (!form.name.trim() || !form.username.trim() || !form.email.trim() || !form.password || !form.department) {
      const message = 'Name, username, email, password and department are required.'
      setError(message)
      toast.push(message, 'error')
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      const message = 'Enter a valid email address.'
      setError(message)
      toast.push(message, 'error')
      return
    }
    if (form.password.length < 6) {
      const message = 'Password must be at least 6 characters.'
      setError(message)
      toast.push(message, 'error')
      return
    }
    setBusy(true)
    try {
      await userService.createStaff({
        name: form.name.trim(),
        username: form.username.trim(),
        email: form.email.trim(),
        password: form.password,
        department: form.department,
      })
      emitDataChanged()
      toast.push(`Staff account created for ${form.name.trim()}.`, 'success')
      setModalOpen(false)
      setForm(EMPTY)
      await load()
    } catch (err) {
      const message = apiError(err)
      setError(message)
      toast.push(message, 'error')
    } finally {
      setBusy(false)
    }
  }

  if (!users) return <Spinner />
  const staff = users.filter((u) => u.role === 'STAFF')
  const customers = users.filter((u) => u.role === 'USER')
  const admins = users.filter((u) => u.role === 'ADMIN')
  const accountsForRole = (role) => role === 'STAFF' ? staff : customers
  const renderDeleteControls = (role) => {
    const isSelecting = selectionRole === role
    const accounts = accountsForRole(role)
    const allSelected = accounts.length > 0 && accounts.every((account) => selectedIds.includes(account.id))
    if (!isSelecting) {
      return (
        <button type="button" className="btn btn-ghost" onClick={() => toggleDeleteMode(role)}>
          Select to delete
        </button>
      )
    }
    return (
      <div className="account-delete-actions">
        <button
          type="button"
          className="btn btn-ghost"
          disabled={!accounts.length || deleting}
          onClick={() => setSelectedIds(allSelected ? [] : accounts.map((account) => account.id))}
        >
          {allSelected ? 'Clear selection' : 'Select all'}
        </button>
        <button type="button" className="btn btn-ghost" disabled={deleting} onClick={() => toggleDeleteMode(role)}>
          Cancel
        </button>
        <button
          type="button"
          className="btn btn-primary"
          disabled={!selectedIds.length || deleting}
          onClick={() => deleteSelected(role)}
        >
          {deleting ? 'Deleting…' : `Delete selected (${selectedIds.length})`}
        </button>
      </div>
    )
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-title">Staff & Users</h1>
          <p className="page-sub">{customers.length} user(s) · {staff.length} staff member(s) · {admins.length} administrator(s)</p>
        </div>
        <button type="button" className="btn btn-primary" onClick={() => setModalOpen(true)}>
          <IconPlus size={16} /> Add Staff Member
        </button>
      </div>

      {loadError && <div className="alert alert-error">{loadError}</div>}

      <section className="card staff-directory-section">
        <div className="panel row-between staff-directory-heading">
          <div><span className="dashboard-eyebrow">CUSTOMER ACCOUNTS</span><h2 className="card-title mt-8">Users</h2></div>
          <div className="account-delete-actions">
            <span className="staff-directory-count">{customers.length}</span>
            {renderDeleteControls('USER')}
          </div>
        </div>
        {customers.length ? (
          <div className="table-wrap">
            <table className="data-table">
              <thead><tr>{selectionRole === 'USER' && <th>Select</th>}<th>Name</th><th>Email</th><th>Account type</th></tr></thead>
              <tbody>{customers.map((customer) => (
                <tr key={customer.id}>
                  {selectionRole === 'USER' && (
                    <td>
                      <input
                        className="account-select-checkbox"
                        type="checkbox"
                        checked={selectedIds.includes(customer.id)}
                        onChange={() => toggleSelected(customer.id)}
                        aria-label={`Select ${accountName(customer.name, 'user account')} for deletion`}
                        disabled={deleting}
                      />
                    </td>
                  )}
                  <td className="cell-strong">{accountName(customer.name, 'Unnamed account')}</td>
                  <td className="cell-muted">{customer.email}</td>
                  <td><RoleBadge role={customer.role} /></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ) : <EmptyState icon={<IconUsers size={26} />} title="No user accounts found" />}
      </section>

      <section className="card staff-directory-section">
        <div className="panel row-between staff-directory-heading">
          <div><span className="dashboard-eyebrow">SERVICE TEAM</span><h2 className="card-title mt-8">Staff members</h2><p className="card-sub">Team members and their assigned service areas</p></div>
          <div className="account-delete-actions">
            <span className="staff-directory-count">{staff.length}</span>
            {renderDeleteControls('STAFF')}
          </div>
        </div>
        {staff.length ? (
          <div className="staff-directory-grid">
            {staff.map((member) => (
              <article className="staff-directory-card" key={member.id}>
                {selectionRole === 'STAFF' && (
                  <input
                    className="account-select-checkbox"
                    type="checkbox"
                    checked={selectedIds.includes(member.id)}
                    onChange={() => toggleSelected(member.id)}
                    aria-label={`Select ${accountName(member.name, 'staff account')} for deletion`}
                    disabled={deleting}
                  />
                )}
                <div className="staff-directory-avatar" aria-hidden="true">{initials(member.name)}</div>
                <div className="staff-directory-info">
                  <h3>{accountName(member.name, 'Unnamed staff member')}</h3>
                  <p>{member.email}</p>
                  <div className="staff-directory-badges">
                    <RoleBadge role={member.role} />
                    {member.department ? <DeptBadge department={member.department} /> : <span className="muted small">No department</span>}
                  </div>
                </div>
              </article>
            ))}
          </div>
        ) : <EmptyState icon={<IconUsers size={26} />} title="No staff members yet" hint="Create a staff account to add someone to the service team." />}
      </section>

      {admins.length > 0 && (
        <section className="card staff-directory-section">
          <div className="panel row-between staff-directory-heading">
            <div><span className="dashboard-eyebrow">SYSTEM ACCESS</span><h2 className="card-title mt-8">Administrators</h2><p className="card-sub">The primary administrator account is protected from deletion.</p></div>
            <span className="staff-directory-count">{admins.length}</span>
          </div>
          <div className="staff-directory-grid">
            {admins.map((admin) => (
              <article className="staff-directory-card" key={admin.id}>
                <div className="staff-directory-avatar" aria-hidden="true">{initials(admin.name)}</div>
                <div className="staff-directory-info">
                  <h3>{accountName(admin.name, 'Unnamed administrator')}</h3>
                  <p>{admin.email}</p>
                  <div className="staff-directory-badges"><RoleBadge role={admin.role} /></div>
                </div>
              </article>
            ))}
          </div>
        </section>
      )}

      <Modal open={modalOpen} title="Add staff member" onClose={() => setModalOpen(false)}>
        {error && <div className="alert alert-error">{error}</div>}
        <form onSubmit={submit} noValidate id="staff-form">
          <div className="field">
            <label className="label" htmlFor="sname">
              Full name <span className="required">*</span>
            </label>
            <input id="sname" className="input" value={form.name} onChange={set('name')} autoFocus placeholder="e.g. Priya Nair" />
          </div>
          <div className="field">
            <label className="label" htmlFor="susername">
              Username <span className="required">*</span>
            </label>
            <input id="susername" className="input" value={form.username} onChange={set('username')} placeholder="e.g. priya.nair" />
          </div>
          <div className="field">
            <label className="label" htmlFor="semail">
              Email <span className="required">*</span>
            </label>
            <input id="semail" type="email" className="input" value={form.email} onChange={set('email')} placeholder="priya@resolvenow.com" />
          </div>
          <div className="form-row">
            <div className="field">
              <label className="label" htmlFor="spassword">
                Temp password <span className="required">*</span>
              </label>
              <input id="spassword" type="password" className="input" value={form.password} onChange={set('password')} placeholder="Min. 6 characters" autoComplete="new-password" />
            </div>
            <div className="field">
              <label className="label" htmlFor="sdept">
                Department
              </label>
              <select id="sdept" className="select" value={form.department} onChange={set('department')}>
                {DEPARTMENTS.map((d) => (
                  <option key={d} value={d}>
                    {d}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </form>
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
          <button type="button" className="btn btn-ghost" onClick={() => setModalOpen(false)} disabled={busy}>
            Cancel
          </button>
          <button type="submit" form="staff-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Creating…' : 'Create Staff Account'}
          </button>
        </div>
      </Modal>
    </>
  )
}