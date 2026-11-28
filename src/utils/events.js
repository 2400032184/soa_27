// Tiny window-event bus so pages can tell each other "data changed"
// (e.g. after assigning a complaint, the navbar badge refreshes).

const EVT = 'rn:data-changed'
const STORAGE_EVT = 'rn:data-changed:revision'

export function emitDataChanged() {
  window.dispatchEvent(new Event(EVT))
  try {
    localStorage.setItem(STORAGE_EVT, `${Date.now()}-${Math.random()}`)
  } catch (error) {
    console.error('Unable to notify other tabs that data changed', error)
  }
}

/** Subscribe to data-change events. Returns an unsubscribe function. */
export function onDataChanged(cb) {
  const handleStorage = (event) => {
    if (event.key === STORAGE_EVT) cb()
  }
  window.addEventListener(EVT, cb)
  window.addEventListener('storage', handleStorage)
  return () => {
    window.removeEventListener(EVT, cb)
    window.removeEventListener('storage', handleStorage)
  }
}