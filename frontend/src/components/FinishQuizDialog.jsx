import { useState } from 'react'
import { finishQuiz, ApiError } from '../api.js'
import ConfirmDialog from './ConfirmDialog.jsx'

/** Potvrda završetka kviza. onFinished dobiva kviz sa statusom "finished". */
export default function FinishQuizDialog({ quiz, onFinished, onClose }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const confirm = async () => {
    setBusy(true)
    setError(null)
    try {
      onFinished(await finishQuiz(quiz.id))
    } catch (err) {
      setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Završetak trenutno nije moguć. Pokušaj ponovno.')
      setBusy(false)
    }
  }

  return (
    <ConfirmDialog title="Završiti kviz?" confirmLabel="Da, završi kviz" cancelLabel="Ne, još ne"
                   busyLabel="Završavam…" delaySeconds={3} busy={busy} error={error}
                   onConfirm={confirm} onCancel={onClose}>
      <p>Završiti kviz <strong>{quiz.name}</strong>?</p>
      <p>Kviz dobiva status „Završen”, bodovi se više ne mogu mijenjati i prikazuje se konačni poredak timova.
        Ovu radnju ne možeš poništiti.</p>
    </ConfirmDialog>
  )
}
