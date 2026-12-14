import { useEffect, useState } from 'react'
import { getMyResults } from '../api.js'
import { Link } from '../router.jsx'
import { formatQuizDate } from '../quiz.js'

// Rezultati za sudionika: završeni kvizovi na kojima je sudjelovao njegov tim, s poveznicom na konačni poredak.
export default function ResultsPage() {
  const [results, setResults] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getMyResults().then(setResults).catch(() => setError('Rezultati trenutno nisu dostupni.'))
  }, [])

  return (
    <section className="results">
      <h1>Moji rezultati</h1>
      <p className="panel__note">Rezultati kviza dostupni su kad organizator završi kviz.</p>

      {error && <p className="panel__error">{error}</p>}
      {results && results.length === 0 && (
        <p className="panel__note">Tvoji timovi još nisu sudjelovali ni na jednom završenom kvizu.</p>
      )}
      {results && results.length > 0 && (
        <ul className="quiz-list">
          {results.map((r) => (
            <li key={`${r.quizId}-${r.teamId}`} className="quiz-card">
              <div className="quiz-card__top">
                <strong>{r.quizName}</strong>
                <span className="badge badge--finished">Završen</span>
              </div>
              <div className="quiz-card__meta">
                {formatQuizDate(r.startsAt)} · {r.location} · tim <strong>{r.teamName}</strong>
              </div>
              <div className="quiz-card__actions">
                <Link to={`/quizzes/standings?quiz=${r.quizId}`} className="btn btn--small">Konačni poredak</Link>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
