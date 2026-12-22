import { useEffect, useState } from 'react'
import { getAvailableQuizzes } from '../api.js'
import { Link } from '../router.jsx'
import { freeSpotsLabel, formatQuizDate } from '../quiz.js'
import Icon from '../components/Icon.jsx'
import DateTile, { formatTime } from '../components/DateTile.jsx'

// Popis dostupnih kvizova (T-19): samo nadolazeći i neotkazani, najbliži prvi. Klik otvara detalje.
export default function QuizzesPage() {
  const [quizzes, setQuizzes] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getAvailableQuizzes().then(setQuizzes).catch(() => setError('Kvizovi trenutno nisu dostupni.'))
  }, [])

  return (
    <section className="page-wide">
      <header className="page-hero">
        <h1>Dostupni <em>kvizovi</em></h1>
        <p className="page-hero__lead">Odaberi kviz, prijavi svoj tim i vidimo se za šankom.</p>
      </header>
      {error && <p className="panel__error">{error}</p>}
      {quizzes && quizzes.length === 0 && (
        <div className="empty">
          <span className="empty__icon"><Icon name="pint" size={30} /></span>
          <h2>Još nema nadolazećih kvizova</h2>
          <p>Čim organizator objavi novi kviz, pojavit će se ovdje. Svrati uskoro!</p>
        </div>
      )}
      {quizzes && quizzes.length > 0 && (
        <ul className="quiz-grid">
          {quizzes.map((q) => {
            const taken = q.maxTeams - q.freeSpots
            const fill = q.maxTeams > 0 ? Math.round((taken / q.maxTeams) * 100) : 0
            return (
              <li key={q.id}>
                <Link to={`/quizzes/details?quiz=${q.id}`} className="qcard">
                  <span className="qcard__cover">
                    <DateTile iso={q.startsAt} />
                    {q.full
                      ? <span className="badge badge--full">Popunjeno</span>
                      : <span className="badge badge--open">Otvoren za prijave</span>}
                  </span>
                  <span className="qcard__body">
                    <strong className="qcard__title">{q.name}</strong>
                    <span className="qcard__meta">
                      <span><Icon name="clock" size={15} /><span className="sr-only">{formatQuizDate(q.startsAt)}</span><span aria-hidden="true">{formatTime(q.startsAt)}</span></span>
                      <span><Icon name="mapPin" size={15} />{q.location}</span>
                    </span>
                    <span className="qcard__cap">
                      <span className="qcard__cap-row"><span>{freeSpotsLabel(q)}</span><b>{taken} / {q.maxTeams}</b></span>
                      <span className={`bar${fill >= 85 ? ' bar--hot' : ''}`}><span style={{ width: `${Math.max(fill, 3)}%` }} /></span>
                    </span>
                  </span>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
