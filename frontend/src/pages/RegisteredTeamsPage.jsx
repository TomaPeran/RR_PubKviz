import { useEffect, useState } from 'react'
import { getRegisteredTeams, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { formatQuizDate } from '../quiz.js'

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
      <h1>Prijavljeni timovi – {data.quizName}</h1>
      <p className="registered-teams__count">
        Prijavljeno <strong>{data.registered}</strong> / maksimalno <strong>{data.maxTeams}</strong>
      </p>

      {data.teams.length === 0
        ? <p className="panel__note">Na ovaj kviz još nije prijavljen nijedan tim.</p>
        : (
          <div className="score-table__wrap" tabIndex={0} role="region" aria-labelledby="registered-caption">
            <table className="score-table registered-teams__table">
              <caption id="registered-caption">Timovi redom prijave</caption>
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
                    <td>{i + 1}.</td>
                    <th scope="row">{t.teamName}</th>
                    <td>{t.leaderName}</td>
                    <td>{memberLabel(t.memberCount)}</td>
                    <td>{formatQuizDate(t.registeredAt)}</td>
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
