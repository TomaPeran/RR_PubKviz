import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import Icon from './Icon.jsx'

/**
 * Prozor za potvrdu opasne radnje. Gumb za potvrdu je blokiran prvih `delaySeconds`
 * sekundi (zadano 5), da se radnja ne potvrdi iz navike ili slučajnim klikom.
 * Odbrojavanje se računa prema stvarnom satu, pa ne "kasni" ni kad je kartica u pozadini.
 *
 * Gumb "Ne" je u fokusu pri otvaranju; Esc i klik na pozadinu zatvaraju prozor.
 */
export default function ConfirmDialog({
  title,
  children,
  confirmLabel = 'Da',
  cancelLabel = 'Ne',
  busyLabel = 'Radim…',
  delaySeconds = 5,
  busy = false,
  error = null,
  onConfirm,
  onCancel,
}) {
  const [secondsLeft, setSecondsLeft] = useState(delaySeconds)
  const dialogRef = useRef(null)
  const cancelRef = useRef(null)
  const locked = secondsLeft > 0

  useEffect(() => {
    const endsAt = Date.now() + delaySeconds * 1000
    const id = setInterval(() => {
      const left = Math.max(0, Math.ceil((endsAt - Date.now()) / 1000))
      setSecondsLeft(left)
      if (left === 0) clearInterval(id)
    }, 200)
    return () => clearInterval(id)
  }, [delaySeconds])

  // Zaključaj skrolanje stranice dok je prozor otvoren i vrati fokus na gumb koji ga je otvorio.
  useEffect(() => {
    const previouslyFocused = document.activeElement
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    cancelRef.current?.focus()
    return () => {
      document.body.style.overflow = overflow
      previouslyFocused?.focus?.()
    }
  }, [])

  // Tipke se slušaju na cijelom dokumentu (ne samo na gumbima): kad korisnik klikne na blokirani
  // gumb, fokus pada na stranicu, a Esc i Tab i dalje moraju raditi samo unutar prozora.
  const latest = useRef({})
  latest.current = { busy, onCancel }

  useEffect(() => {
    function onKeyDown(e) {
      const { busy, onCancel } = latest.current
      if (e.key === 'Escape' && !busy) {
        e.preventDefault()
        onCancel()
        return
      }
      if (e.key === 'Tab') {
        const items = [...dialogRef.current.querySelectorAll('button:not(:disabled)')]
        if (items.length === 0) {
          e.preventDefault()
          return
        }
        const first = items[0]
        const last = items[items.length - 1]
        const active = document.activeElement
        if (!dialogRef.current.contains(active)) {
          e.preventDefault()
          ;(e.shiftKey ? last : first).focus()
        } else if (e.shiftKey && active === first) {
          e.preventDefault()
          last.focus()
        } else if (!e.shiftKey && active === last) {
          e.preventDefault()
          first.focus()
        }
      }
    }
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [])

  const confirmText = busy ? busyLabel : locked ? `${confirmLabel} (${secondsLeft})` : confirmLabel

  return createPortal(
    <div
      className="modal-backdrop"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget && !busy) onCancel()
      }}
    >
      <div
        ref={dialogRef}
        className="modal"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="confirm-title"
        aria-describedby="confirm-body"
      >
        <div className="modal__icon">
          <Icon name="alert" size={22} />
        </div>
        <h2 id="confirm-title">{title}</h2>
        <div id="confirm-body" className="modal__body">
          {children}
        </div>

        {error && (
          <p className="auth__error" role="alert">
            {error}
          </p>
        )}

        <div className="modal__actions">
          <button
            type="button"
            ref={cancelRef}
            className="btn btn--ghost"
            onClick={onCancel}
            disabled={busy}
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            className="btn btn--danger"
            disabled={locked || busy}
            onClick={() => {
              if (!locked && !busy) onConfirm()
            }}
          >
            {confirmText}
          </button>
        </div>

        {locked && (
          <div className="modal__timer" aria-hidden="true">
            <span style={{ animationDuration: `${delaySeconds}s` }} />
          </div>
        )}
      </div>
    </div>,
    document.body
  )
}
