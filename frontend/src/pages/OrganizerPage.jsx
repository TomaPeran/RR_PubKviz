import { useEffect, useState } from 'react'
import { getMyQuizzes } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { quizStatusLabel, formatQuizDate } from '../quiz.js'

// Stranica samo za Organizatora: popis njegovih kvizova i kreiranje novog.
export default function OrganizerPage() {
  const { search } = useLocation()
  const justCreated = new URLSearchParams(search).get('created') === '1'
  const [quizzes, setQuizzes] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getMyQuizzes().then(setQuizzes).catch((e) => setError(e.message))
  }, [])

  return (
    <section>
      <div className="page__head">
        <h1>Moji kvizovi</h1>
        <Link to="/organizer/quizzes/new" className="btn btn--small">+ Novi kviz</Link>
      </div>

      {justCreated && <p className="auth__success">Kviz je kreiran i otvoren za prijave.</p>}
      {error && <p className="panel__error">Kvizovi nisu dostupni ({error}).</p>}

      {quizzes && quizzes.length === 0 && (
        <p className="panel__note">Još nemaš nijedan kviz. Kreiraj prvi gumbom „Novi kviz“.</p>
      )}

      {quizzes && quizzes.length > 0 && (
        <ul className="quiz-list">
          {quizzes.map((q) => (
            <li key={q.id} className="quiz-card">
              <div className="quiz-card__top">
                <strong>{q.name}</strong>
                <span className={`badge badge--${q.status}`}>{quizStatusLabel(q.status)}</span>
              </div>
              <div className="quiz-card__meta">
                {formatQuizDate(q.startsAt)} · {q.location} · do {q.maxTeams} timova
              </div>
              {q.description && <p className="quiz-card__desc">{q.description}</p>}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
