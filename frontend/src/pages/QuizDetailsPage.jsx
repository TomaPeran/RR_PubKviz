import { useEffect, useState } from 'react'
import { getAvailableQuiz, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import { useAuth } from '../auth.jsx'
import RegisterTeam from '../components/RegisterTeam.jsx'
import { formatQuizDate, freeSpotsLabel, isQuizEditable, isQuizStarted, quizStatusLabel } from '../quiz.js'

// Detalji kviza (T-19). Kviz se bira parametrom ?quiz=<id> jer router ne podržava parametre u putanji.
export default function QuizDetailsPage() {
  const { search } = useLocation()
  const { user } = useAuth()
  const quizId = new URLSearchParams(search).get('quiz')
  const [quiz, setQuiz] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    setQuiz(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    getAvailableQuiz(quizId)
      .then(setQuiz)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Kviz trenutno nije dostupan.'))
  }, [quizId])

  if (error) {
    return (
      <section>
        <h1>Kviz</h1>
        <p className="panel__error">{error}</p>
        <Link to="/quizzes" className="link">← Dostupni kvizovi</Link>
      </section>
    )
  }
  if (!quiz) return <p className="panel__note">Učitavam…</p>

  const open = quiz.status === 'open'
  // Pitanja se sudionicima prikazuju tek kad organizator pokrene kviz (isto pravilo provjerava i backend).
  const started = isQuizStarted(quiz)
  return (
    <section className="quiz-details">
      <div className="page__head">
        <h1>{quiz.name}</h1>
        {!open
          ? <span className={`badge badge--${quiz.status}`}>{quizStatusLabel(quiz.status)}</span>
          : quiz.full && <span className="badge badge--full">Popunjeno</span>}
      </div>

      <dl className="quiz-details__facts">
        <dt>Datum i vrijeme</dt><dd>{formatQuizDate(quiz.startsAt)}</dd>
        <dt>Lokacija</dt><dd>{quiz.location}</dd>
        <dt>Organizator</dt><dd>{quiz.organizerName}</dd>
        <dt>Mjesta za timove</dt>
        <dd>{quiz.full ? `Sva mjesta su popunjena (${quiz.maxTeams})` : freeSpotsLabel(quiz)}</dd>
      </dl>

      {quiz.description && <p className="quiz-details__desc">{quiz.description}</p>}

      <Registration quiz={quiz} role={user.role} onRegistered={setQuiz} />

      {started && (
        <p className="quiz-details__links">
          <Link to={`/quizzes/play?quiz=${quiz.id}`} className="btn">Prikaži pitanja</Link>
          {quiz.status === 'finished' && (
            <Link to={`/quizzes/standings?quiz=${quiz.id}`} className="btn btn--ghost">Konačni poredak</Link>
          )}
        </p>
      )}

      <Link to="/quizzes" className="link">← Dostupni kvizovi</Link>
    </section>
  )
}

// Prijava je moguća dok je kviz otvoren i nije počeo (isto pravilo provjerava backend).
function Registration({ quiz, role, onRegistered }) {
  if (!isQuizEditable(quiz)) {
    return <p className="panel__note">Na ovaj kviz više se ne mogu prijavljivati timovi.</p>
  }
  if (role !== 'Participant') {
    return <p className="panel__note">Timove na kviz prijavljuju sudionici koji su voditelji tima.</p>
  }
  return <RegisterTeam quiz={quiz} onRegistered={onRegistered} />
}
