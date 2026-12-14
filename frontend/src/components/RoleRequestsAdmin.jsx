import { useEffect, useState } from 'react'
import { getRoleRequests, approveRoleRequest, rejectRoleRequest, ApiError } from '../api.js'
import { formatQuizDate } from '../quiz.js'
import ConfirmDialog from './ConfirmDialog.jsx'
import { REQUEST_LABELS } from './OrganizerRequestCard.jsx'

const DECISIONS = {
  approve: {
    call: approveRoleRequest, title: 'Odobriti zahtjev?', confirm: 'Da, odobri', busy: 'Odobravam…',
    body: (r) => <>Korisnik <strong>{r.userName}</strong> dobit će ulogu <strong>Organizator</strong>.</>,
    done: (r) => `Zahtjev je odobren. ${r.userName} sada ima ulogu Organizator.`,
  },
  reject: {
    call: rejectRoleRequest, title: 'Odbiti zahtjev?', confirm: 'Da, odbij', busy: 'Odbijam…',
    body: (r) => <>Korisnik <strong>{r.userName}</strong> ostaje sudionik i može poslati novi zahtjev.</>,
    done: (r) => `Zahtjev korisnika ${r.userName} je odbijen.`,
  },
}

/** Popis zahtjeva za ulogu organizatora (najprije oni na čekanju) s odobravanjem i odbijanjem. */
export default function RoleRequestsAdmin({ onDecided }) {
  const [requests, setRequests] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState('')
  const [pending, setPending] = useState(null)
  const [busy, setBusy] = useState(false)
  const [dialogError, setDialogError] = useState(null)

  const load = () => getRoleRequests().then(setRequests).catch(() => setError('Zahtjevi trenutno nisu dostupni.'))
  useEffect(() => { load() }, [])

  async function decide() {
    const { request, kind } = pending
    setBusy(true)
    setDialogError(null)
    try {
      await DECISIONS[kind].call(request.id)
      setNotice(DECISIONS[kind].done(request))
      setPending(null)
      load()
      onDecided()
    } catch (e) {
      setDialogError(e instanceof ApiError && e.fieldErrors.form ? e.fieldErrors.form : 'Odluka nije spremljena.')
      load()
    } finally {
      setBusy(false)
    }
  }

  const waiting = requests?.filter((r) => r.status === 'pending').length ?? 0
  return (
    <div className="users">
      <h2 id="requests-title">Zahtjevi za ulogu organizatora {waiting > 0 && <span className="badge badge--request-pending">{waiting} na čekanju</span>}</h2>
      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>
      {error && <p className="panel__error">{error}</p>}
      {requests && (
        <RequestList requests={requests} onDecide={(request, kind) => { setDialogError(null); setPending({ request, kind }) }} />
      )}
      {pending && (
        <DecisionDialog pending={pending} busy={busy} error={dialogError}
                        onConfirm={decide} onCancel={() => setPending(null)} />
      )}
    </div>
  )
}

function DecisionDialog({ pending, busy, error, onConfirm, onCancel }) {
  const d = DECISIONS[pending.kind]
  return (
    <ConfirmDialog title={d.title} confirmLabel={d.confirm} busyLabel={d.busy} delaySeconds={2}
                   busy={busy} error={error} onConfirm={onConfirm} onCancel={onCancel}>
      <p>{d.body(pending.request)}</p>
    </ConfirmDialog>
  )
}

function RequestList({ requests, onDecide }) {
  if (requests.length === 0) return <p className="panel__note">Nema zahtjeva.</p>
  return (
    <div className="users__wrapper" tabIndex={0} role="region" aria-labelledby="requests-title">
      <table className="users__table role-requests__table">
        <thead>
          <tr><th scope="col">Korisnik</th><th scope="col">E-mail</th><th scope="col">Poslano</th><th scope="col">Status</th><th scope="col">Odluka</th></tr>
        </thead>
        <tbody>
          {requests.map((r) => (
            <tr key={r.id}>
              <th scope="row">{r.userName}</th>
              <td>{r.userEmail}</td>
              <td><time dateTime={r.requestedAt}>{formatQuizDate(r.requestedAt)}</time></td>
              <td><span className={`badge badge--request-${r.status}`}>{REQUEST_LABELS[r.status]}</span></td>
              <td>
                {r.status === 'pending'
                  ? (
                    <span className="role-requests__actions">
                      <button type="button" className="btn btn--small" onClick={() => onDecide(r, 'approve')}
                              aria-label={`Odobri zahtjev: ${r.userName}`}>Odobri</button>
                      <button type="button" className="btn btn--small btn--outline-danger" onClick={() => onDecide(r, 'reject')}
                              aria-label={`Odbij zahtjev: ${r.userName}`}>Odbij</button>
                    </span>
                  )
                  : <span className="panel__note">{r.processedBy}{r.processedAt && `, ${formatQuizDate(r.processedAt)}`}</span>}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
