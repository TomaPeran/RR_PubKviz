import { useEffect, useState } from 'react'
import { getRegisteredTeams, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { formatQuizDate } from '../quiz.js'
import Initials from '../components/Initials.jsx'

const memberLabel = (n) => {
  const lastTwo = n % 100
  if (n % 10 === 1 && lastTwo !== 11) return `${n} član`
  if ([2, 3, 4].includes(n % 10) && ![12, 13, 14].includes(lastTwo)) return `${n} člana`
  return `${n} članova`
}

// Prijavljeni timovi kviza – samo organizator koji je kreirao kviz. Kviz se bira s ?quiz=<id>.
export default function RegisteredTeamsPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    setData(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    getRegisteredTeams(quizId)
      .then(setData)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Popis timova trenutno nije dostupan.'))
  }, [quizId])

  if (error) {
    return (
      <section>
        <h1>Prijavljeni timovi</h1>
        <p className="panel__error">{error}</p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!data) return <p className="panel__note">Učitavam…</p>

  return (
    <section className="registered-teams">
      <header className="page-hero">
        <p className="eyebrow">{data.quizName}</p>
        <h1>Prijavljeni <em>timovi</em></h1>
      </header>
      <div className="capacity">
        <div className="capacity__numbers">
          <b>{data.registered}</b><span>/ {data.maxTeams}</span>
          <small>prijavljenih timova</small>
        </div>
        <span className={`bar${data.registered / Math.max(data.maxTeams, 1) >= 0.85 ? ' bar--hot' : ''}`}>
          <span style={{ width: `${Math.max(3, Math.round((data.registered / Math.max(data.maxTeams, 1)) * 100))}%` }} />
        </span>
        <small className="capacity__free">Slobodnih mjesta: {Math.max(0, data.maxTeams - data.registered)}</small>
      </div>

      {data.teams.length === 0
        ? <p className="panel__note">Na ovaj kviz još nije prijavljen nijedan tim.</p>
        : (
          <div className="table-card" tabIndex={0} role="region" aria-labelledby="registered-caption">
            <table className="data-table registered-teams__table">
              <caption id="registered-caption" className="sr-only">Timovi redom prijave</caption>
              <thead>
                <tr>
                  <th scope="col">#</th>
                  <th scope="col">Tim</th>
                  <th scope="col">Voditelj</th>
                  <th scope="col">Članovi</th>
                  <th scope="col">Prijavljen</th>
                </tr>
              </thead>
              <tbody>
                {data.teams.map((t, i) => (
                  <tr key={t.teamId}>
                    <td className="cell-rank">{i + 1}</td>
                    <th scope="row"><span className="cell-person"><Initials name={t.teamName} />{t.teamName}</span></th>
                    <td>{t.leaderName}</td>
                    <td><span className="badge badge--role">{memberLabel(t.memberCount)}</span></td>
                    <td className="cell-muted">{formatQuizDate(t.registeredAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

      <Link to="/organizer" className="link">← Moji kvizovi</Link>
    </section>
  )
}
