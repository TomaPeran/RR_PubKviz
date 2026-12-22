import { createQuiz } from '../api.js'
import { navigate } from '../router.jsx'
import QuizForm, { EMPTY_QUIZ } from '../components/QuizForm.jsx'

export default function CreateQuizPage() {
  async function onSubmit(data) {
    await createQuiz(data)
    navigate('/organizer?created=1')
  }

  return (
    <section>
      <header className="page-hero">
        <h1>Novi <em>kviz</em></h1>
        <p className="page-hero__lead">Nakon spremanja dodaj pitanja: 3 lagana, 3 srednja i 3 teška.</p>
      </header>
      <QuizForm initial={EMPTY_QUIZ} submitLabel="Kreiraj kviz" onSubmit={onSubmit} />
    </section>
  )
}
