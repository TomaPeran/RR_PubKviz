import { useEffect, useState } from 'react'
import { getQuiz, getQuizPlay, presentLive, getLiveStats, ApiError } from '../api.js'
import { Link, navigate, useLocation } from '../router.jsx'
import AnswerMask from '../components/AnswerMask.jsx'
import FinishQuizDialog from '../components/FinishQuizDialog.jsx'

const LETTERS = ['A', 'B', 'C', 'D']

/** Gdje je prezentacija stala (pitanje i je li odgovor prikazan), da osvježavanje stranice ne krene ispočetka. */
const storageKey = (quizId) => `presentation-${quizId}`
function loadStep(quizId) {
  try {
    const saved = JSON.parse(sessionStorage.getItem(storageKey(quizId)))
    return Number.isInteger(saved?.index) ? { index: saved.index, revealed: !!saved.revealed } : null
  } catch {
    return null
  }
}
function saveStep(quizId, step) {
  try { sessionStorage.setItem(storageKey(quizId), JSON.stringify(step)) } catch { /* privatni prozor */ }
}

/**
 * Prezentacijski način rada (za projektor): preko cijelog zaslona trenutno pitanje i ponuđeni odgovori.
 * Organizator gumbima otkriva točan odgovor i prelazi na sljedeće pitanje; na novom pitanju odgovor je
 * opet skriven. Dostupno samo organizatoru kviza koji je u tijeku. Kviz se bira parametrom ?quiz=<id>.
 */
export default function PresentationPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [quiz, setQuiz] = useState(null)
  const [play, setPlay] = useState(null)
  const [live, setLive] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    setQuiz(null)
    setPlay(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    // Stanje s mobitela (koje je pitanje na ekranu), da prezentacija u novoj kartici ne krene ispočetka.
    Promise.all([getQuiz(quizId), getQuizPlay(quizId), getLiveStats(quizId).catch(() => null)])
      .then(([q, p, l]) => { setQuiz(q); setPlay(p); setLive(l) })
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form
        : 'Prezentacija trenutno nije dostupna.'))
  }, [quizId])

  if (error || (quiz && quiz.status !== 'in_progress')) {
    return (
      <section>
        <h1>Prezentacija</h1>
        <p className="panel__error">
          {error ?? 'Prezentacija je dostupna samo dok je kviz u tijeku. Najprije pokreni kviz.'}
        </p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!quiz || !play) return <p className="panel__note">Učitavam…</p>

  return <Presentation quiz={quiz} questions={play.questions} live={live} />
}

function Presentation({ quiz, questions, live }) {
  const total = questions.length
  const [step, setStep] = useState(() => {
    const saved = loadStep(quiz.id)
    if (saved && saved.index < total) return saved
    const index = live?.position == null ? -1 : questions.findIndex((q) => q.position === live.position)
    return index >= 0 ? { index, revealed: live.revealed } : { index: 0, revealed: false }
  })
  const [done, setDone] = useState(false)
  const question = questions[step.index]
  const last = step.index === total - 1

  useEffect(() => { saveStep(quiz.id, step) }, [quiz.id, step])

  // Mobiteli timova prikazuju pitanje koje je na prezentaciji; otkrivanjem odgovora timovi dobiju bodove.
  const position = question?.position
  const [answered, setAnswered] = useState(null)
  useEffect(() => {
    if (done || position == null) return
    presentLive(quiz.id, position, step.revealed).then(setAnswered).catch(() => {})
  }, [quiz.id, position, step.revealed, done])
  useEffect(() => {
    if (done) return
    const timer = setInterval(() => getLiveStats(quiz.id).then(setAnswered).catch(() => {}), 2000)
    return () => clearInterval(timer)
  }, [quiz.id, done])

  // Sljedeći korak: najprije otkrij odgovor, zatim prijeđi na sljedeće pitanje (s ponovno skrivenim odgovorom).
  function advance() {
    if (!step.revealed) setStep((s) => ({ ...s, revealed: true }))
    else if (!last) setStep((s) => ({ index: s.index + 1, revealed: false }))
    else setDone(true)
  }

  function leaveTo(path) {
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    navigate(path)
  }
  const exit = () => leaveTo('/organizer')

  // Tipkovnica (npr. daljinski za prezentacije): desna strelica, razmak ili PageDown = sljedeći korak.
  useEffect(() => {
    function onKey(e) {
      if (e.target instanceof HTMLButtonElement) return // gumb već reagira na razmak/Enter
      if (['ArrowRight', ' ', 'PageDown'].includes(e.key)) {
        e.preventDefault()
        advance()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  return (
    <div className="present" role="dialog" aria-modal="true" aria-label={`Prezentacija: ${quiz.name}`}>
      <header className="present__bar">
        <strong className="present__quiz">{quiz.name}</strong>
        {total > 0 && !done && (
          <span className="present__counter" aria-live="polite">Pitanje {step.index + 1}/{total}</span>
        )}
        {total > 0 && !done && answered && answered.position === position && answered.teams > 0 && (
          <span className="present__answered">Odgovorilo: {answered.answered}/{answered.teams} timova</span>
        )}
        <span className="present__tools">
          <FullscreenButton />
          <button type="button" className="present__tool" onClick={exit}>Izađi</button>
        </span>
      </header>

      {total === 0 ? (
        <main className="present__stage">
          <p className="present__text">Kviz nema pitanja.</p>
        </main>
      ) : done ? (
        <EndScreen quiz={quiz} onFinished={() => leaveTo(`/quizzes/standings?quiz=${quiz.id}&finished=1`)} />
      ) : (
        <main className="present__stage" key={question.id}>
          <p className="present__category">{question.categoryName}</p>
          <h1 className="present__text">{question.text}</h1>

          {question.type === 'text' ? (
            <div className="present__text-answer">
              <AnswerMask mask={question.answerMask} />
              {step.revealed && (
                <p className="present__correct-text">✓ {question.textAnswer}</p>
              )}
            </div>
          ) : (
            <ol className="present__answers">
              {question.answers.map((answer, i) => {
                const correct = step.revealed && question.correctAnswer === i
                const dimmed = step.revealed && !correct
                return (
                  <li key={LETTERS[i]}
                      className={`present__answer${correct ? ' present__answer--correct' : ''}${dimmed ? ' present__answer--dim' : ''}`}>
                    <span className="present__letter">{LETTERS[i]}</span>
                    <span>{answer}</span>
                    {correct && <span className="present__check" aria-label="točan odgovor">✓</span>}
                  </li>
                )
              })}
            </ol>
          )}

          <div className="present__controls">
            {!step.revealed ? (
              <button type="button" className="btn present__btn" onClick={advance} autoFocus>
                Prikaži točan odgovor
              </button>
            ) : (
              <button type="button" className="btn present__btn" onClick={advance} autoFocus>
                {last ? 'Završi prezentaciju' : 'Sljedeće pitanje →'}
              </button>
            )}
          </div>
        </main>
      )}
    </div>
  )
}

/** Kraj prezentacije: pregled bodova ili završetak kviza (kviz prelazi u stanje „Završen”). */
function EndScreen({ quiz, onFinished }) {
  const [finishing, setFinishing] = useState(false)
  return (
    <main className="present__stage">
      <p className="present__text">To su sva pitanja!</p>
      <p className="present__hint">Provjeri bodove timova, a zatim završi kviz.</p>
      <div className="present__controls">
        <Link to={`/organizer/quizzes/scores?quiz=${quiz.id}`} className="btn btn--ghost present__btn">Bodovi</Link>
        <button type="button" className="btn present__btn" onClick={() => setFinishing(true)}>Završi kviz</button>
      </div>
      {finishing && <FinishQuizDialog quiz={quiz} onFinished={onFinished} onClose={() => setFinishing(false)} />}
    </main>
  )
}

/** Prikaz preko cijelog zaslona (za projektor); preglednik ga sam isključi tipkom Esc. */
function FullscreenButton() {
  const [full, setFull] = useState(() => !!document.fullscreenElement)
  useEffect(() => {
    const onChange = () => setFull(!!document.fullscreenElement)
    document.addEventListener('fullscreenchange', onChange)
    return () => document.removeEventListener('fullscreenchange', onChange)
  }, [])
  if (!document.documentElement.requestFullscreen) return null
  const toggle = () => (full
    ? document.exitFullscreen()
    : document.documentElement.requestFullscreen()).catch(() => {})
  return (
    <button type="button" className="present__tool" onClick={toggle}>
      {full ? 'Izađi iz cijelog zaslona' : 'Cijeli zaslon'}
    </button>
  )
}
