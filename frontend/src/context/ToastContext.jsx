// Lightweight toast notification system.

import { createContext, useCallback, useContext, useRef, useState } from 'react'
import { IconAlert, IconBell, IconCheck, IconX } from '../components/icons'

const ToastContext = createContext(null)

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const idRef = useRef(0)

  const push = useCallback((message, type = 'info') => {
    const id = ++idRef.current
    setToasts((t) => [...t, { id, message, type }])
    setTimeout(() => {
      setToasts((t) => t.filter((x) => x.id !== id))
    }, 5000)
  }, [])

  return (
    <ToastContext.Provider value={{ push }}>
      {children}
      <div className="toast-wrap">
        {toasts.map((toast) => {
          const Icon = toast.type === 'success' ? IconCheck : toast.type === 'error' ? IconAlert : IconBell
          const title = toast.type === 'success' ? 'Success' : toast.type === 'error' ? 'Please check' : 'Notice'

          return (
            <div
              key={toast.id}
              className={`toast t-${toast.type}`}
              role={toast.type === 'error' ? 'alert' : 'status'}
              aria-live={toast.type === 'error' ? 'assertive' : 'polite'}
            >
              <span className="toast-icon"><Icon size={18} /></span>
              <div className="toast-content">
                <strong>{title}</strong>
                <span>{toast.message}</span>
              </div>
              <button
                type="button"
                className="toast-dismiss"
                onClick={() => setToasts((current) => current.filter((item) => item.id !== toast.id))}
                aria-label="Dismiss notification"
              >
                <IconX size={15} />
              </button>
            </div>
          )
        })}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const ctx = useContext(ToastContext)
  if (!ctx) throw new Error('useToast must be used inside <ToastProvider>')
  return ctx
}