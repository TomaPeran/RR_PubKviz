import { useEffect, useState } from 'react'
import { getAdminQuizzes } from '../api.js'
import { formatQuizDate, quizStatusLabel } from '../quiz.js'
import Initials from '../components/Initials.jsx'

// Filtri iz zadatka; "Zatvoren" (kviz nije pokrenut u roku) vidi se pod "Svi".
const FILTERS = ['', 'open', 'in_progress', 'finished', 'cancelled']

// Administratorski pregled svih kvizova u sustavu, s filtrom po statusu (filtrira backend).
export default function AdminQuizzesPage() {
  const [status, setStatus] = useState('')
  const [quizzes, setQuizzes] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let current = true
    setQuizzes(null)
    setError(null)
    getAdminQuizzes(status)
      .then((list) => current && setQuizzes(list))
      .catch(() => current && setError('Popis kvizova trenutno nije dostupan.'))
    // Brzo prebacivanje filtra: stariji odgovor ne smije prebrisati noviji.
    return () => { current = false }
  }, [status])

  return (
    <section className="users">
      <header className="page-hero">
        <h1 id="admin-quizzes-title">Svi <em>kvizovi</em></h1>
        <p className="page-hero__lead">Pregled kvizova svih organizatora, s filtrom po statusu.</p>
      </header>
      <fieldset className="status-filter">
        <legend className="field__label">Status</legend>
        {FILTERS.map((s) => (
          <label key={s || 'all'} className="status-filter__option">
            <input type="radio" name="quiz-status" value={s} checked={status === s}
                   onChange={() => setStatus(s)} />
            {s ? quizStatusLabel(s) : 'Svi'}
          </label>
        ))}
      </fieldset>

      {error && <p className="panel__error">{error}</p>}
      {!error && !quizzes && <p className="panel__note">Učitavam kvizove…</p>}
      {quizzes && <QuizTable quizzes={quizzes} filtered={status !== ''} />}
    </section>
  )
}

function QuizTable({ quizzes, filtered }) {
  if (quizzes.length === 0) {
    return <p className="panel__note">{filtered ? 'Nema kvizova u ovom statusu.' : 'U sustavu još nema kvizova.'}</p>
  }
  return (
    <>
      <p className="field__hint" role="status">Prikazano kvizova: {quizzes.length}</p>
      <div className="users__wrapper" tabIndex={0} role="region" aria-labelledby="admin-quizzes-title">
        <table className="users__table admin-quizzes__table">
          <thead>
            <tr><th scope="col">Kviz</th><th scope="col">Organizator</th><th scope="col">Datum</th><th scope="col">Status</th></tr>
          </thead>
          <tbody>
            {quizzes.map((q) => (
              <tr key={q.id}>
                <th scope="row">{q.name}</th>
                <td>
                  <span className="cell-person">
                    <Initials name={q.organizerName} />
                    <span className="cell-stack">{q.organizerName}<small>{q.organizerEmail}</small></span>
                  </span>
                </td>
                <td className="cell-muted"><time dateTime={q.startsAt}>{formatQuizDate(q.startsAt)}</time></td>
                <td><span className={`badge badge--${q.status}`}>{quizStatusLabel(q.status)}</span></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}
