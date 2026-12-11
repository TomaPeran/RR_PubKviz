import { useEffect, useState } from 'react'
import { getAvailableQuizzes } from '../api.js'
import { Link } from '../router.jsx'
import { formatQuizDate, freeSpotsLabel } from '../quiz.js'

// Popis dostupnih kvizova (T-19): samo nadolazeći i neotkazani, najbliži prvi. Klik otvara detalje.
export default function QuizzesPage() {
  const [quizzes, setQuizzes] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getAvailableQuizzes().then(setQuizzes).catch(() => setError('Kvizovi trenutno nisu dostupni.'))
  }, [])

  return (
    <section>
      <h1>Dostupni kvizovi</h1>
      {error && <p className="panel__error">{error}</p>}
      {quizzes && quizzes.length === 0 && (
        <p className="panel__note">Trenutno nema nadolazećih kvizova. Svrati uskoro!</p>
      )}
      {quizzes && quizzes.length > 0 && (
        <ul className="quiz-list">
          {quizzes.map((q) => (
            <li key={q.id}>
              <Link to={`/quizzes/details?quiz=${q.id}`} className="quiz-card quiz-card--link">
                <div className="quiz-card__top">
                  <strong>{q.name}</strong>
                  {q.full
                    ? <span className="badge badge--full">Popunjeno</span>
                    : <span className="badge badge--open">{freeSpotsLabel(q)}</span>}
                </div>
                <div className="quiz-card__meta">{formatQuizDate(q.startsAt)} · {q.location}</div>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
