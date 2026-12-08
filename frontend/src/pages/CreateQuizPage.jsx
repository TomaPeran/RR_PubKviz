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
      <h1>Novi kviz</h1>
      <QuizForm initial={EMPTY_QUIZ} submitLabel="Kreiraj kviz" onSubmit={onSubmit} />
    </section>
  )
}
