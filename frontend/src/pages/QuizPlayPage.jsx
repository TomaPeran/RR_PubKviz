import { useEffect, useState } from 'react'
import { getQuizPlay, checkTextAnswer, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import AnswerMask from '../components/AnswerMask.jsx'

const LETTERS = ['A', 'B', 'C', 'D']

// Prikaz pitanja tijekom kviza, jedno po jedno. Kviz se bira parametrom ?quiz=<id>.
export default function QuizPlayPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [play, setPlay] = useState(null)
  const [error, setError] = useState(null)
  const [index, setIndex] = useState(0)

  useEffect(() => {
    setPlay(null)
    setError(null)
    setIndex(0)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    getQuizPlay(quizId)
      .then(setPlay)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Pitanja trenutno nisu dostupna.'))
  }, [quizId])

  if (error) {
    return (
      <section>
        <h1>Kviz</h1>
        <p className="panel__error">{error}</p>
        <Link to={`/quizzes/details?quiz=${quizId}`} className="link">← Detalji kviza</Link>
      </section>
    )
  }
  if (!play) return <p className="panel__note">Učitavam…</p>

  const back = play.organizerView
    ? <Link to="/organizer" className="link">← Moji kvizovi</Link>
    : <Link to={`/quizzes/details?quiz=${play.quizId}`} className="link">← Detalji kviza</Link>
  const total = play.questions.length

  return (
    <section className="quiz-play">
      <div className="page__head">
        <h1>{play.quizName}</h1>
        {play.organizerView && <span className="badge">Organizatorski prikaz</span>}
      </div>

      {total === 0
        ? <p className="panel__note">Kviz još nema pitanja.</p>
        : <QuestionStep play={play} index={index} setIndex={setIndex} />}

      {back}
    </section>
  )
}

function QuestionStep({ play, index, setIndex }) {
  const total = play.questions.length
  const question = play.questions[index]
  const first = index === 0
  const last = index === total - 1
  // Upisani odgovori i rezultati provjere po pitanju, da ostanu pri listanju naprijed-natrag.
  const [typed, setTyped] = useState({})
  const updateTyped = (patch) => setTyped((t) => ({ ...t, [question.id]: { ...t[question.id], ...patch } }))

  return (
    <>
      <div className="quiz-play__progress">
        <label htmlFor="quiz-play-progress" aria-live="polite">Pitanje {index + 1}/{total}</label>
        <progress id="quiz-play-progress" max={total} value={index + 1} />
      </div>

      <article className="quiz-play__card">
        <p className="quiz-play__category">{question.categoryName}</p>
        <h2 className="quiz-play__text">{question.text}</h2>
        {question.type === 'text'
          ? <TextAnswer quizId={play.quizId} question={question} state={typed[question.id] ?? {}}
                        onChange={updateTyped} />
          : <ChoiceAnswers question={question} organizerView={play.organizerView} />}
      </article>

      <nav className="quiz-play__nav" aria-label="Navigacija kroz pitanja">
        <button type="button" className="btn btn--ghost" disabled={first} onClick={() => setIndex(index - 1)}>
          ← Prethodno
        </button>
        <button type="button" className="btn" disabled={last} onClick={() => setIndex(index + 1)}>
          Sljedeće →
        </button>
      </nav>
    </>
  )
}

function ChoiceAnswers({ question, organizerView }) {
  return (
    <ol className="quiz-play__answers">
      {question.answers.map((answer, i) => {
        const correct = organizerView && question.correctAnswer === i
        return (
          <li key={LETTERS[i]} className={correct ? 'quiz-play__answer quiz-play__answer--correct' : 'quiz-play__answer'}>
            <span className="quiz-play__letter">{LETTERS[i]}</span>
            <span>{answer}</span>
            {correct && <span className="quiz-play__mark">✓ Točan odgovor</span>}
          </li>
        )
      })}
    </ol>
  )
}

/**
 * Pitanje s upisom: crtice umjesto slova točnog odgovora, polje za odgovor i provjera na backendu
 * (točan odgovor natjecatelju nikad ne dolazi u preglednik). `state` = { value, result, error, busy }.
 */
function TextAnswer({ quizId, question, state, onChange }) {
  const { value = '', result = null, error = null, busy = false } = state
  const inputId = `text-answer-${question.id}`

  async function onSubmit(e) {
    e.preventDefault()
    if (!value.trim()) {
      onChange({ error: 'Upiši odgovor', result: null })
      return
    }
    onChange({ busy: true, error: null, result: null })
    try {
      const { correct } = await checkTextAnswer(quizId, question.id, value)
      onChange({ busy: false, result: correct })
    } catch (err) {
      const message = err instanceof ApiError
        ? err.fieldErrors.answer ?? err.fieldErrors.form
        : null
      onChange({ busy: false, error: message ?? 'Odgovor trenutno nije moguće provjeriti.' })
    }
  }

  return (
    <form className="quiz-play__text-answer" onSubmit={onSubmit} noValidate>
      <p className="quiz-play__mask"><AnswerMask mask={question.answerMask} /></p>
      {question.textAnswer && (
        <p className="quiz-play__mark">✓ Točan odgovor: <strong>{question.textAnswer}</strong></p>
      )}
      <label className="field__label" htmlFor={inputId}>Tvoj odgovor</label>
      <div className="quiz-play__answer-input">
        <div className="field__control">
          <input id={inputId} maxLength={100} autoComplete="off" autoCapitalize="none" spellCheck={false}
                 enterKeyHint="send" value={value} aria-invalid={!!error}
                 aria-describedby={`${inputId}-result`}
                 onChange={(e) => onChange({ value: e.target.value, result: null, error: null })} />
        </div>
        <button type="submit" className="btn" disabled={busy}>{busy ? 'Provjeravam…' : 'Provjeri'}</button>
      </div>
      <div id={`${inputId}-result`} role="status">
        {error && <p className="field__error">{error}</p>}
        {result === true && <p className="auth__success">Točno!</p>}
        {result === false && <p className="auth__error">Netočno. Pokušaj ponovno.</p>}
      </div>
    </form>
  )
}
