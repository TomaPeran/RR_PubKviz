import { useEffect, useState } from 'react'
import { getStandings, getMyTeams, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { useAuth } from '../auth.jsx'
import Icon from '../components/Icon.jsx'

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
        <Link to={participant ? '/results' : '/'} className="link">← Natrag</Link>
      </section>
    )
  }
  if (!data) return <p className="panel__note">Učitavam…</p>

  return (
    <section className="standings">
      <header className="page-hero">
        <p className="eyebrow">{data.quizName}</p>
        <h1>Konačni <em>poredak</em></h1>
      </header>
      {justFinished && <p className="auth__success">Kviz je završen. Bodovi su zaključani.</p>}

      {data.places.length === 0
        ? <p className="panel__note">Na kviz nije bio prijavljen nijedan tim.</p>
        : <>
            <Podium places={data.places} />
            <StandingsList places={data.places} myTeams={myTeams} />
          </>}

      {participant
        ? <Link to="/results" className="link">← Povijest kvizova</Link>
        : <Link to="/" className="link">← Kvizovi</Link>}
    </section>
  )
}

/** Podij za prva tri mjesta (pobjednik u sredini). Tim s istim brojem bodova dijeli mjesto. */
function Podium({ places }) {
  const top = places.slice(0, 3)
  // Redoslijed na ekranu: 2. mjesto lijevo, 1. u sredini, 3. desno.
  const order = [top[1], top[0], top[2]].filter(Boolean)
  return (
    <div className="podium" aria-hidden="true">
      {order.map((p) => {
        const step = p === top[0] ? 1 : p === top[1] ? 2 : 3
        return (
          <div key={p.teamName} className={`podium__step podium__step--${step}`}>
            {step === 1 && <span className="podium__crown"><Icon name="crown" size={30} /></span>}
            <span className="podium__avatar">{p.teamName.slice(0, 2).toUpperCase()}</span>
            <strong className="podium__team">{p.teamName}</strong>
            <b className="podium__points">{formatPoints(p.total)}</b>
            <small>bodova · {p.rank}. mjesto</small>
          </div>
        )
      })}
    </div>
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
