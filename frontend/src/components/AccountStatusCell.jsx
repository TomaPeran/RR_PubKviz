import { useState } from 'react'
import { activateUser, deactivateUser, ApiError } from '../api.js'
import ConfirmDialog from './ConfirmDialog.jsx'

const formError = (e, fallback) => (e instanceof ApiError && e.fieldErrors.form ? e.fieldErrors.form : fallback)

/**
 * Deaktivacija (uz potvrdu) i ponovna aktivacija računa u retku tablice korisnika.
 * Vlastiti račun administrator ne može deaktivirati; backend to isto odbija.
 */
export default function AccountStatusCell({ user, isMe, onChanged }) {
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  if (isMe) return <span className="panel__note">Tvoj račun</span>

  async function change(call, message) {
    setBusy(true)
    setError(null)
    try {
      const updated = await call(user.id)
      setConfirming(false)
      onChanged(updated, message)
    } catch (e) {
      setError(formError(e, 'Promjena nije spremljena.'))
    } finally {
      setBusy(false)
    }
  }

  if (!user.active) {
    return (
      <>
        <button type="button" className="btn btn--small btn--ghost" disabled={busy}
                aria-label={`Aktiviraj račun: ${user.name}`}
                onClick={() => change(activateUser, `Račun korisnika ${user.name} ponovno je aktivan.`)}>
          {busy ? 'Aktiviram…' : 'Aktiviraj'}
        </button>
        {error && <p className="panel__error" role="alert">{error}</p>}
      </>
    )
  }

  return (
    <>
      <button type="button" className="btn btn--small btn--outline-danger"
              aria-label={`Deaktiviraj račun: ${user.name}`}
              onClick={() => { setError(null); setConfirming(true) }}>
        Deaktiviraj
      </button>
      {confirming && (
        <ConfirmDialog title="Deaktivirati račun?" confirmLabel="Da, deaktiviraj" busyLabel="Deaktiviram…"
                       delaySeconds={2} busy={busy} error={error}
                       onConfirm={() => change(deactivateUser, `Račun korisnika ${user.name} je deaktiviran.`)}
                       onCancel={() => setConfirming(false)}>
          <p>Korisnik <strong>{user.name}</strong> ({user.email}) više se neće moći prijaviti, a ako je sada prijavljen, bit će odjavljen.</p>
          <p>Račun možeš kasnije ponovno aktivirati.</p>
        </ConfirmDialog>
      )}
    </>
  )
}
