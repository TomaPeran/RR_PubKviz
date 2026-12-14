import { useEffect, useState } from 'react'
import { getMyRoleRequest, sendRoleRequest, me } from '../api.js'
import { useAuth } from '../auth.jsx'
import { formatQuizDate } from '../quiz.js'

export const REQUEST_LABELS = { pending: 'Na čekanju', approved: 'Odobren', rejected: 'Odbijen' }

/**
 * Zahtjev za ulogu organizatora na profilu. Sudionik ga šalje i vidi stanje; kad ga administrator odobri,
 * uloga u sesiji se osvježi, pa se odmah pojave organizatorske stranice u izborniku.
 */
export default function OrganizerRequestCard() {
  const { user } = useAuth()
  const participant = user.role === 'Participant'
  const [request, setRequest] = useMyRoleRequest(participant)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function send() {
    setBusy(true)
    setError('')
    try {
      setRequest(await sendRoleRequest())
    } catch (e) {
      setError(e.fieldErrors?.form ?? 'Zahtjev trenutno nije moguće poslati.')
    } finally {
      setBusy(false)
    }
  }

  if (request === undefined) return null
  if (!participant && request?.status !== 'approved') return null

  return (
    <div className="profile__card" aria-labelledby="organizer-request">
      <h2 id="organizer-request">Uloga organizatora</h2>
      <RequestStatus request={request} />
      {error && <p className="auth__error" role="alert">{error}</p>}
      {participant && request?.status !== 'pending' && <SendButton again={!!request} busy={busy} onSend={send} />}
    </div>
  )
}

function SendButton({ again, busy, onSend }) {
  const label = again ? 'Pošalji novi zahtjev' : 'Pošalji zahtjev'
  return (
    <div className="quiz-form__actions">
      <button type="button" className="btn" onClick={onSend} disabled={busy}>{busy ? 'Šaljem…' : label}</button>
    </div>
  )
}

/** Najnoviji vlastiti zahtjev (undefined dok se učitava, null ako ga nema). */
function useMyRoleRequest(participant) {
  const { setUser } = useAuth()
  const [request, setRequest] = useState(undefined)

  useEffect(() => {
    getMyRoleRequest().then(setRequest).catch(() => setRequest(null))
  }, [])

  // Uloga u sesiji je od prijave; nakon odobrenja backend već zna da je korisnik organizator.
  useEffect(() => {
    if (request?.status === 'approved' && participant) me().then(setUser).catch(() => {})
  }, [request, participant, setUser])

  return [request, setRequest]
}

function RequestStatus({ request }) {
  if (!request) {
    return <p className="panel__note">Želiš li i sam organizirati kvizove? Pošalji zahtjev administratoru.</p>
  }
  const sent = formatQuizDate(request.requestedAt)
  const messages = {
    pending: <>Zahtjev poslan {sent} čeka odluku administratora.</>,
    approved: <>Zahtjev je odobren. Sada imaš ulogu <strong>Organizator</strong>.</>,
    rejected: <>Zahtjev poslan {sent} je odbijen. Možeš poslati novi.</>,
  }
  return (
    <p role="status" className="role-request__status">
      <span className={`badge badge--request-${request.status}`}>{REQUEST_LABELS[request.status]}</span>{' '}
      {messages[request.status]}
    </p>
  )
}
