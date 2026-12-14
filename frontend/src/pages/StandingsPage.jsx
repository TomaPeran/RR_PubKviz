import { useEffect, useState } from 'react'
import { getStandings, getMyTeams, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { useAuth } from '../auth.jsx'

const formatPoints = (n) => Number(n).toLocaleString('hr-HR', { maximumFractionDigits: 2 })

// Konačni poredak završenog kviza – za svakog prijavljenog korisnika. Kviz se bira s ?quiz=<id>.
export default function StandingsPage() {
  const { search } = useLocation()
  const params = new URLSearchParams(search)
  const quizId = params.get('quiz')
  const justFinished = params.get('finished') === '1'
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const { user } = useAuth()
  const participant = user?.role === 'Participant'
  const myTeams = useMyTeamNames(participant)

  useEffect(() => {
    setData(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    getStandings(quizId)
      .then(setData)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Poredak trenutno nije dostupan.'))
  }, [quizId])

  if (error) {
    return (
      <section>
        <h1>Konačni poredak</h1>
        <p className="panel__error">{error}</p>
        <Link to={participant ? '/results' : '/quizzes'} className="link">← Natrag</Link>
      </section>
    )
  }
  if (!data) return <p className="panel__note">Učitavam…</p>

  return (
    <section className="standings">
      <h1>Konačni poredak – {data.quizName}</h1>
      {justFinished && <p className="auth__success">Kviz je završen. Bodovi su zaključani.</p>}

      {data.places.length === 0
        ? <p className="panel__note">Na kviz nije bio prijavljen nijedan tim.</p>
        : <StandingsList places={data.places} myTeams={myTeams} />}

      {participant
        ? <Link to="/results" className="link">← Povijest kvizova</Link>
        : <Link to="/quizzes" className="link">← Kvizovi</Link>}
    </section>
  )
}

function StandingsList({ places, myTeams }) {
  return (
    <ol className="standings__list">
      {places.map((p) => {
        const mine = myTeams.has(p.teamName)
        return (
          <li key={p.teamName}
              className={`standings__place standings__place--${Math.min(p.rank, 4)}${mine ? ' standings__place--mine' : ''}`}
              aria-current={mine ? 'true' : undefined}>
            <span className="standings__rank">{p.rank}.</span>
            <span className="standings__team">
              {p.teamName}
              {mine && <span className="badge standings__mine">Tvoj tim</span>}
            </span>
            <span className="standings__total">{formatPoints(p.total)} <small>bod.</small></span>
          </li>
        )
      })}
    </ol>
  )
}

/**
 * Nazivi timova u kojima je sudionik član, za isticanje na ljestvici (nazivi timova su jedinstveni).
 * Organizator i administrator nemaju timove, pa za njih ostaje prazan skup.
 */
function useMyTeamNames(participant) {
  const [names, setNames] = useState(() => new Set())
  useEffect(() => {
    if (!participant) return
    getMyTeams()
      .then((teams) => setNames(new Set(teams.map((t) => t.name))))
      .catch(() => {}) // ljestvica se prikazuje i bez isticanja
  }, [participant])
  return names
}
