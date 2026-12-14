import { useEffect, useState } from 'react'
import { getMyLedTeams, registerTeam, cancelRegistration, ApiError } from '../api.js'
import { Link } from '../router.jsx'
import ConfirmDialog from './ConfirmDialog.jsx'

const formError = (err, fallback) => (err instanceof ApiError && err.fieldErrors.form) || fallback

/**
 * Prijava tima na otvoren kviz (T-21). Prijaviti može samo voditelj, pa se nude samo timovi koje korisnik vodi.
 * onRegistered dobiva kviz s novim brojem slobodnih mjesta.
 */
export default function RegisterTeam({ quiz, onRegistered }) {
  const [teams, setTeams] = useState(null)
  const [teamId, setTeamId] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  useEffect(() => {
    getMyLedTeams(quiz.id)
      .then(setTeams)
      .catch((err) => setError(formError(err, 'Tvoji timovi trenutno nisu dostupni.')))
  }, [quiz.id])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      const result = await registerTeam(quiz.id, Number(teamId))
      setTeams((list) => list.map((t) => (t.id === result.teamId ? { ...t, registered: true } : t)))
      setTeamId('')
      setNotice(`Tim „${result.teamName}” je uspješno prijavljen na kviz.`)
      onRegistered(result.quiz)
    } catch (err) {
      setError(formError(err, 'Prijava trenutno nije moguća. Pokušaj ponovno.'))
    } finally {
      setBusy(false)
    }
  }

  const onCancelled = (result) => {
    setTeams((list) => list.map((t) => (t.id === result.teamId ? { ...t, registered: false } : t)))
    setError(null)
    setNotice(`Prijava tima „${result.teamName}” je otkazana. Jedno mjesto na kvizu ponovno je slobodno.`)
    onRegistered(result.quiz)
  }

  if (!teams) return error ? <p className="panel__error">{error}</p> : null

  const registered = teams.filter((t) => t.registered)
  const available = teams.filter((t) => !t.registered)
  return (
    <div className="quiz-register">
      <h2>Prijava tima</h2>
      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>

      {teams.length === 0 && (
        <p className="panel__note">
          Tim na kviz može prijaviti samo voditelj tima. <Link to="/teams" className="link">Kreiraj svoj tim</Link>
        </p>
      )}
      {registered.length > 0 && <RegisteredTeams quiz={quiz} teams={registered} onCancelled={onCancelled} />}
      {available.length > 0 && (quiz.full
        ? <p className="panel__note">Kviz je popunjen, prijava novih timova nije moguća.</p>
        : <TeamPicker teams={available} teamId={teamId} setTeamId={setTeamId} busy={busy} onSubmit={submit} />)}
      {error && <p className="panel__error">{error}</p>}
    </div>
  )
}

/** Prijavljeni timovi koje korisnik vodi; prijava se otkazuje tek nakon potvrde. */
function RegisteredTeams({ quiz, teams, onCancelled }) {
  const [target, setTarget] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const open = (team) => {
    setError(null)
    setTarget(team)
  }

  const confirm = async () => {
    setBusy(true)
    setError(null)
    try {
      onCancelled(await cancelRegistration(quiz.id, target.id))
      setTarget(null)
    } catch (err) {
      setError(formError(err, 'Otkazivanje trenutno nije moguće. Pokušaj ponovno.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <ul className="quiz-register__teams">
        {teams.map((t) => (
          <li key={t.id}>
            <span>Prijavljen: <strong>{t.name}</strong></span>
            <button type="button" className="btn btn--small btn--outline-danger" onClick={() => open(t)}>
              Otkaži prijavu
            </button>
          </li>
        ))}
      </ul>
      {target && (
        <ConfirmDialog title="Otkazati prijavu?" confirmLabel="Da, otkaži prijavu" cancelLabel="Ne, zadrži"
                       busyLabel="Otkazujem…" delaySeconds={3} busy={busy} error={error}
                       onConfirm={confirm} onCancel={() => setTarget(null)}>
          <p>Otkazati prijavu tima <strong>{target.name}</strong> na kviz <strong>{quiz.name}</strong>?</p>
          <p>Mjesto će postati slobodno za druge timove{quiz.freeSpots === 0 ? ', pa ga možda više nećeš moći vratiti' : ''}.</p>
        </ConfirmDialog>
      )}
    </>
  )
}

function TeamPicker({ teams, teamId, setTeamId, busy, onSubmit }) {
  return (
    <form className="team-inline" onSubmit={onSubmit}>
      <div className="field">
        <label className="field__label" htmlFor="register-team">Tim koji vodiš</label>
        <div className="field__control">
          <select id="register-team" required value={teamId} onChange={(e) => setTeamId(e.target.value)}>
            <option value="" disabled>Odaberi tim</option>
            {teams.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </select>
        </div>
      </div>
      <button type="submit" className="btn" disabled={busy}>{busy ? 'Prijavljujem…' : 'Prijavi tim'}</button>
    </form>
  )
}
