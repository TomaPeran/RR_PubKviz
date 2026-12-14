import { useEffect, useState } from 'react'
import { getMyResults } from '../api.js'
import { Link } from '../router.jsx'
import { formatQuizDate } from '../quiz.js'

const formatPoints = (n) => Number(n).toLocaleString('hr-HR', { maximumFractionDigits: 2 })

// Povijest kvizova za sudionika: završeni kvizovi njegovih timova, od najnovijeg (redoslijed daje backend).
export default function ResultsPage() {
  const [results, setResults] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getMyResults().then(setResults).catch(() => setError('Povijest kvizova trenutno nije dostupna.'))
  }, [])

  return (
    <section className="results">
      <h1>Povijest kvizova</h1>
      <p className="panel__note">Kviz se ovdje pojavi kad ga organizator završi. Najnoviji su na vrhu.</p>

      {error && <p className="panel__error">{error}</p>}
      {results && results.length === 0 && (
        <p className="panel__note">Tvoji timovi još nisu sudjelovali ni na jednom završenom kvizu.</p>
      )}
      {results && results.length > 0 && (
        <ol className="quiz-list">
          {results.map((r) => <ResultCard key={`${r.quizId}-${r.teamId}`} result={r} />)}
        </ol>
      )}
    </section>
  )
}

function ResultCard({ result: r }) {
  return (
    <li className="quiz-card">
      <div className="quiz-card__top">
        <strong>{r.quizName}</strong>
        <span className="badge badge--finished">Završen</span>
      </div>
      <div className="quiz-card__meta">
        <time dateTime={r.startsAt}>{formatQuizDate(r.startsAt)}</time> · {r.location} · tim <strong>{r.teamName}</strong>
      </div>
      <dl className="results__stats">
        <div>
          <dt>Mjesto</dt>
          <dd>{r.rank}.</dd>
        </div>
        <div>
          <dt>Bodovi</dt>
          <dd>{formatPoints(r.total)}</dd>
        </div>
      </dl>
      <div className="quiz-card__actions">
        <Link to={`/quizzes/standings?quiz=${r.quizId}`} className="btn btn--small">Konačni poredak</Link>
      </div>
    </li>
  )
}
