import { useState } from 'react'
import { startQuiz, ApiError } from '../api.js'
import ConfirmDialog from './ConfirmDialog.jsx'

/** Potvrda pokretanja kviza. onStarted dobiva kviz sa statusom "in_progress". */
export default function StartQuizDialog({ quiz, onStarted, onClose }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const confirm = async () => {
    setBusy(true)
    setError(null)
    try {
      onStarted(await startQuiz(quiz.id))
    } catch (err) {
      setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Pokretanje trenutno nije moguće. Pokušaj ponovno.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <ConfirmDialog title="Pokrenuti kviz?" confirmLabel="Da, pokreni" cancelLabel="Ne, još ne"
                   busyLabel="Pokrećem…" delaySeconds={2} busy={busy} error={error}
                   onConfirm={confirm} onCancel={onClose}>
      <p>Pokrenuti kviz <strong>{quiz.name}</strong>?</p>
      <p>Kviz prelazi u status „U tijeku”, prijave novih timova se zatvaraju, a sudionici mogu vidjeti pitanja.
        Ovu radnju ne možeš poništiti.</p>
    </ConfirmDialog>
  )
}
