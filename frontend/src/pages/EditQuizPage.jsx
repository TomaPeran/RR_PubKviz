import { useEffect, useState } from 'react'
import { getQuiz, getAvailableQuiz, updateQuiz, ApiError } from '../api.js'
import { Link, navigate, useLocation } from '../router.jsx'
import { isQuizEditable } from '../quiz.js'
import QuizForm, { quizToValues } from '../components/QuizForm.jsx'

// Uređivanje kviza; samo organizator koji ga je kreirao, i ne za završen ili otkazan kviz (provjerava i backend).
export default function EditQuizPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [quiz, setQuiz] = useState(null)
  const [registeredTeams, setRegisteredTeams] = useState(0)
  const [error, setError] = useState(null)

  useEffect(() => {
    setQuiz(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    // Broj prijavljenih timova (maksimum se ne smije smanjiti ispod njega); backend to svejedno provjerava.
    getAvailableQuiz(quizId).then((q) => setRegisteredTeams(q.registeredTeams)).catch(() => {})
    getQuiz(quizId)
      .then(setQuiz)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Kviz trenutno nije dostupan.'))
  }, [quizId])

  async function onSubmit(data) {
    await updateQuiz(quiz.id, data)
    navigate('/organizer?updated=1')
  }

  const blocked = error ?? (quiz && !isQuizEditable(quiz) ? 'Kviz se više ne može uređivati jer je završen, otkazan ili je već počeo' : null)
  if (blocked) {
    return (
      <section>
        <h1>Uredi kviz</h1>
        <p className="panel__error">{blocked}</p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!quiz) return <p className="panel__note">Učitavam…</p>

  return (
    <section>
      <h1>Uredi kviz</h1>
      <QuizForm initial={quizToValues(quiz)} submitLabel="Spremi izmjene" onSubmit={onSubmit}
                registeredTeams={registeredTeams} />
    </section>
  )
}
