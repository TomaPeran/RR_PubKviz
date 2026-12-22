import { useEffect, useState } from 'react'
import { getMyQuizzes, cancelQuiz, ApiError } from '../api.js'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import StartQuizDialog from '../components/StartQuizDialog.jsx'
import FinishQuizDialog from '../components/FinishQuizDialog.jsx'
import { Link, navigate, useLocation } from '../router.jsx'
import { quizStatusLabel, formatQuizDate, isQuizEditable, isQuizStartable } from '../quiz.js'

// Stranica samo za Organizatora: popis njegovih kvizova i kreiranje novog.
export default function OrganizerPage() {
  const { search } = useLocation()
  const params = new URLSearchParams(search)
  const justCreated = params.get('created') === '1'
  const justUpdated = params.get('updated') === '1'
  const [quizzes, setQuizzes] = useState(null)
  const [error, setError] = useState(null)

  // Otkazivanje kviza: koji kviz se otkazuje (otvara prozor), je li zahtjev u tijeku, greška i poruka o uspjehu.
  const [cancelTarget, setCancelTarget] = useState(null)
  const [cancelling, setCancelling] = useState(false)
  const [cancelError, setCancelError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [startTarget, setStartTarget] = useState(null)
  // Upravo pokrenut kviz: nudi se prezentacijski način rada.
  const [justStarted, setJustStarted] = useState(null)
  const [finishTarget, setFinishTarget] = useState(null)

  useEffect(() => {
    getMyQuizzes().then(setQuizzes).catch((e) => setError(e.message))
  }, [])

  function openCancel(quiz) {
    setNotice(null)
    setJustStarted(null)
    setCancelError(null)
    setCancelTarget(quiz)
  }

  async function confirmCancel() {
    setCancelling(true)
    setCancelError(null)
    try {
      const updated = await cancelQuiz(cancelTarget.id)
      setQuizzes((list) => list.map((q) => (q.id === updated.id ? updated : q)))
      setNotice(`Kviz „${cancelTarget.name}“ je otkazan.`)
      setCancelTarget(null)
    } catch (err) {
      setCancelError(
        err instanceof ApiError && err.fieldErrors.form
          ? err.fieldErrors.form
          : 'Otkazivanje trenutno nije moguće. Pokušaj ponovno.'
      )
      // Popis možda više nije točan (npr. kviz je u međuvremenu već otkazan) – osvježi ga.
      getMyQuizzes().then(setQuizzes).catch(() => {})
    } finally {
      setCancelling(false)
    }
  }

  function openStart(quiz) {
    setNotice(null)
    setJustStarted(null)
    setStartTarget(quiz)
  }

  function onStarted(updated) {
    setQuizzes((list) => list.map((q) => (q.id === updated.id ? updated : q)))
    setNotice(null)
    setJustStarted(updated)
    setStartTarget(null)
  }

  return (
    <section>
      <div className="page__head">
        <h1>Moji kvizovi</h1>
        <span className="page__head-actions">
          <Link to="/organizer/categories" className="btn btn--small btn--ghost">Kategorije</Link>
          <Link to="/organizer/quizzes/new" className="btn btn--small">+ Novi kviz</Link>
        </span>
      </div>

      <Notice notice={notice} justCreated={justCreated} justUpdated={justUpdated} />
      {justStarted && (
        <div className="auth__success started-notice" role="status">
          <span>Kviz „{justStarted.name}“ je pokrenut. Prijave novih timova su zatvorene.</span>
          <Link to={`/organizer/quizzes/present?quiz=${justStarted.id}`} className="btn btn--small">
            Pokreni prezentaciju
          </Link>
        </div>
      )}
      {error && <p className="panel__error">Kvizovi nisu dostupni ({error}).</p>}

      {quizzes && quizzes.length === 0 && (
        <p className="panel__note">Još nemaš nijedan kviz. Kreiraj prvi gumbom „Novi kviz“.</p>
      )}

      {quizzes && quizzes.length > 0 && (
        <ul className="quiz-list">
          {quizzes.map((q) => (
            <QuizCard key={q.id} quiz={q} onCancel={openCancel} onStart={openStart} onFinish={setFinishTarget} />
          ))}
        </ul>
      )}

      {startTarget && (
        <StartQuizDialog quiz={startTarget} onStarted={onStarted} onClose={() => setStartTarget(null)} />
      )}
      {finishTarget && (
        <FinishQuizDialog quiz={finishTarget} onClose={() => setFinishTarget(null)}
                          onFinished={(q) => navigate(`/quizzes/standings?quiz=${q.id}&finished=1`)} />
      )}

      {cancelTarget && (
        <ConfirmDialog
          title="Otkazati kviz?"
          confirmLabel="Da, otkaži kviz"
          cancelLabel="Ne, zadrži"
          busyLabel="Otkazujem…"
          busy={cancelling}
          error={cancelError}
          onConfirm={confirmCancel}
          onCancel={() => setCancelTarget(null)}
        >
          <p>
            Jesi li siguran da želiš otkazati kviz <strong>{cancelTarget.name}</strong>?
          </p>
          <p>Kviz će biti označen kao otkazan. Ovu radnju ne možeš poništiti.</p>
        </ConfirmDialog>
      )}
    </section>
  )
}

/** Poruka o zadnjoj radnji na stranici, inače poruka nakon povratka s kreiranja ili uređivanja kviza. */
function Notice({ notice, justCreated, justUpdated }) {
  if (notice) return <p className="auth__success">{notice}</p>
  if (justCreated) return <p className="auth__success">Kviz je kreiran i otvoren za prijave.</p>
  if (justUpdated) return <p className="auth__success">Izmjene kviza su spremljene.</p>
  return null
}

function QuizCard({ quiz: q, onCancel, onStart, onFinish }) {
  const inactive = q.status === 'cancelled' || q.status === 'closed'
  return (
    <li className={`quiz-card${inactive ? ' quiz-card--cancelled' : ''}`}>
      <div className="quiz-card__top">
        <strong>{q.name}</strong>
        <span className={`badge badge--${q.status}`}>{quizStatusLabel(q.status)}</span>
      </div>
      <div className="quiz-card__meta">
        {formatQuizDate(q.startsAt)} · {q.location} · do {q.maxTeams} timova
      </div>
      {q.description && <p className="quiz-card__desc">{q.description}</p>}
      <div className="quiz-card__actions">
        {isQuizStartable(q) && (
          <button type="button" className="btn btn--small" onClick={() => onStart(q)}>Pokreni kviz</button>
        )}
        {isQuizStartable(q) && (
          <Link to={`/organizer/quizzes/qr?quiz=${q.id}`} className="btn btn--small">QR kod</Link>
        )}
        {q.status === 'in_progress' && (
          <Link to={`/organizer/quizzes/present?quiz=${q.id}`} className="btn btn--small">Prezentacija</Link>
        )}
        {q.status === 'in_progress' && (
          <button type="button" className="btn btn--small" onClick={() => onFinish(q)}>Završi kviz</button>
        )}
        {q.status === 'finished' && (
          <Link to={`/quizzes/standings?quiz=${q.id}`} className="btn btn--small">Poredak</Link>
        )}
        {isQuizEditable(q) && (
          <Link to={`/organizer/quizzes/edit?quiz=${q.id}`} className="btn btn--small btn--ghost">Uredi</Link>
        )}
        <Link to={`/organizer/quizzes/questions?quiz=${q.id}`} className="btn btn--small btn--ghost">Pitanja</Link>
        <Link to={`/quizzes/play?quiz=${q.id}`} className="btn btn--small btn--ghost">Prikaz pitanja</Link>
        <Link to={`/organizer/quizzes/teams?quiz=${q.id}`} className="btn btn--small btn--ghost">Timovi</Link>
        {!inactive && (
          <Link to={`/organizer/quizzes/scores?quiz=${q.id}`} className="btn btn--small btn--ghost">Bodovi</Link>
        )}
        {isQuizEditable(q) && (
          <button type="button" className="btn btn--small btn--outline-danger" onClick={() => onCancel(q)}>
            Otkaži kviz
          </button>
        )}
      </div>
    </li>
  )
}
