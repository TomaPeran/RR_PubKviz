import { useEffect, useRef, useState } from 'react'
import { getLiveState, sendLiveAnswer, ApiError } from '../api.js'
import { Link } from '../router.jsx'
import Brand from '../components/Brand.jsx'
import AnswerMask from '../components/AnswerMask.jsx'

const LETTERS = ['A', 'B', 'C', 'D']
const POLL_MS = 1500

/**
 * Mobilno sučelje voditelja tima (/live?quiz=ID). Prikazuje pitanje koje je organizator stavio na
 * prezentaciju; tim bira A–D ili upisuje odgovor. Odgovor se smije mijenjati dok organizator ne otkrije
 * točan odgovor, a tada mobitel pokaže je li tim pogodio. Stanje se osvježava samo, svakih 1,5 s.
 */
export default function LivePage({ search }) {
  const quizId = new URLSearchParams(search).get('quiz')
  const [state, setState] = useState(null)
  const [error, setError] = useState(null)
  const [offline, setOffline] = useState(false)

  useEffect(() => {
    if (!/^\d+$/.test(quizId ?? '')) { setError('Kviz ne postoji. Skeniraj QR kod ponovno.'); return }
    let stopped = false
    let timer
    async function poll() {
      try {
        const s = await getLiveState(quizId)
        if (stopped) return
        setState(s)
        setOffline(false)
        if (s.status === 'finished' || s.status === 'cancelled' || s.status === 'closed') return
      } catch (err) {
        if (stopped) return
        if (err instanceof ApiError && (err.status === 401 || err.status === 403 || err.status === 404)) {
          setError(err.status === 401
            ? 'Ovaj mobitel nije pridružen kvizu. Skeniraj QR kod ponovno.'
            : err.fieldErrors.form ?? 'Ovaj mobitel nije pridružen kvizu. Skeniraj QR kod ponovno.')
          return
        }
        setOffline(true) // privremeni prekid mreže: nastavljamo pokušavati
      }
      timer = setTimeout(poll, POLL_MS)
    }
    poll()
    return () => { stopped = true; clearTimeout(timer) }
  }, [quizId])

  return (
    <div className="mobile">
      <header className="mobile__bar">
        <Brand />
        {state && <span className="mobile__team">{state.teamName}</span>}
      </header>
      <main className="mobile__body">
        {offline && <p className="mobile__warn">Veza je prekinuta, pokušavam ponovno…</p>}
        {error ? <p className="mobile__error">{error}</p>
          : !state ? <p className="mobile__note">Učitavam…</p>
          : <Screen quizId={quizId} state={state} onState={setState} />}
      </main>
    </div>
  )
}

function Screen({ quizId, state, onState }) {
  if (state.status === 'open') {
    return (
      <Waiting title={state.quizName}
               text="Tim je prijavljen! Čekamo da organizator pokrene kviz." />
    )
  }
  if (state.status === 'finished') {
    return (
      <>
        <Waiting title="Kviz je završio" text="Hvala na sudjelovanju!" />
        <Link to={`/quizzes/standings?quiz=${state.quizId}`} className="btn mobile__big">Konačni poredak</Link>
      </>
    )
  }
  if (state.status !== 'in_progress') {
    return <Waiting title={state.quizName} text="Kviz više nije aktivan." />
  }
  if (!state.current) {
    return <Waiting title={state.quizName} text="Kviz je počeo. Čekamo prvo pitanje…" />
  }
  return <Question key={state.current.id} quizId={quizId} total={state.totalQuestions}
                   q={state.current} onState={onState} />
}

function Waiting({ title, text }) {
  return (
    <div className="mobile__waiting">
      <h1 className="mobile__title">{title}</h1>
      <p className="mobile__note">{text}</p>
      <span className="mobile__pulse" aria-hidden="true" />
    </div>
  )
}

function Question({ quizId, total, q, onState }) {
  const [draft, setDraft] = useState(q.myText ?? '')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState(null)
  const [justSent, setJustSent] = useState(false)
  const sentTimer = useRef()
  useEffect(() => () => clearTimeout(sentTimer.current), [])

  async function send(answer) {
    setSending(true)
    setError(null)
    try {
      onState(await sendLiveAnswer(quizId, q.id, answer))
      setJustSent(true)
      clearTimeout(sentTimer.current)
      sentTimer.current = setTimeout(() => setJustSent(false), 2500)
    } catch (err) {
      const e = err instanceof ApiError ? err.fieldErrors : {}
      setError(e.form ?? e.text ?? e.choice ?? 'Odgovor nije poslan, pokušaj ponovno.')
    } finally {
      setSending(false)
    }
  }

  const answered = q.type === 'text' ? q.myText != null : q.myChoice != null
  const locked = q.revealed || sending

  return (
    <div className="mobile__question">
      <div className="mobile__progress" aria-hidden="true">
        <span style={{ width: `${Math.round((q.position / Math.max(total, 1)) * 100)}%` }} />
      </div>
      <p className="mobile__kicker">Pitanje {q.position}/{total} · {q.categoryName}</p>
      <h1 className="mobile__qtext">{q.text}</h1>

      {q.type === 'text' ? (
        <form className="mobile__form" onSubmit={(e) => { e.preventDefault(); send({ text: draft }) }}>
          <AnswerMask mask={q.answerMask} />
          <input className="mobile__input" value={draft} maxLength={100} disabled={q.revealed}
                 autoComplete="off" autoCapitalize="off" placeholder="Upiši odgovor"
                 aria-label="Odgovor" onChange={(e) => setDraft(e.target.value)} />
          {!q.revealed && (
            <button type="submit" className="btn mobile__big" disabled={locked || !draft.trim()}>
              {answered ? 'Promijeni odgovor' : 'Pošalji odgovor'}
            </button>
          )}
          {q.revealed && <p className="mobile__correct-text">Točan odgovor: <strong>{q.textAnswer}</strong></p>}
        </form>
      ) : (
        <div className="mobile__choices" role="group" aria-label="Ponuđeni odgovori">
          {q.answers.map((answer, i) => {
            const mine = q.myChoice === i
            const correct = q.revealed && q.correctAnswer === i
            const wrong = q.revealed && mine && !correct
            const cls = ['mobile__choice', mine && 'mobile__choice--mine', correct && 'mobile__choice--correct',
              wrong && 'mobile__choice--wrong', q.revealed && !correct && !mine && 'mobile__choice--dim']
              .filter(Boolean).join(' ')
            return (
              <button key={LETTERS[i]} type="button" className={cls} disabled={locked}
                      aria-pressed={mine} onClick={() => send({ choice: i })}>
                <span className="mobile__letter">{LETTERS[i]}</span>
                <span>{answer}</span>
              </button>
            )
          })}
        </div>
      )}

      {error && <p className="mobile__error">{error}</p>}
      <Status q={q} answered={answered} justSent={justSent} />
    </div>
  )
}

function Status({ q, answered, justSent }) {
  if (q.revealed) {
    if (!answered) return <p className="mobile__result">Niste poslali odgovor na ovo pitanje.</p>
    return q.myCorrect
      ? <p className="mobile__result mobile__result--ok"><span className="mobile__result-icon" aria-hidden="true">✓</span>Točno!</p>
      : <p className="mobile__result mobile__result--bad"><span className="mobile__result-icon" aria-hidden="true">✗</span>Netočno</p>
  }
  if (justSent) return <p className="mobile__sent">✓ Odgovor poslan</p>
  if (answered) return <p className="mobile__hint">Odgovor je poslan. Možeš ga promijeniti dok organizator ne otkrije točan odgovor.</p>
  return <p className="mobile__hint">{q.type === 'text' ? 'Upiši odgovor za svoj tim.' : 'Odaberi odgovor za svoj tim.'}</p>
}
