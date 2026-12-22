import { useEffect, useState } from 'react'
import { getMyQuizzes, cancelQuiz, ApiError } from '../api.js'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import StartQuizDialog from '../components/StartQuizDialog.jsx'
import FinishQuizDialog from '../components/FinishQuizDialog.jsx'
import { Link, navigate, useLocation } from '../router.jsx'
import { quizStatusLabel, formatQuizDate, isQuizEditable, isQuizStartable } from '../quiz.js'
import Icon from '../components/Icon.jsx'
import DateTile, { formatTime } from '../components/DateTile.jsx'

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
    <section className="page-wide">
      <header className="page-hero page-hero--row">
        <div>
          <h1>Tvoji <em>kvizovi</em></h1>
          <p className="page-hero__lead">Sve što ti treba za večer kviza na jednom mjestu.</p>
        </div>
        <span className="page__head-actions">
          <Link to="/organizer/categories" className="btn btn--ghost">Kategorije</Link>
          <Link to="/organizer/quizzes/new" className="btn btn--dark"><Icon name="plus" size={18} />Novi kviz</Link>
        </span>
      </header>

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
        <div className="empty">
          <span className="empty__icon"><Icon name="pint" size={30} /></span>
          <h2>Kreiraj svoj prvi kviz</h2>
          <p>Upiši naziv, termin i lokaciju, a zatim dodaj pitanja: 3 lagana, 3 srednja i 3 teška.</p>
          <Link to="/organizer/quizzes/new" className="btn btn--dark"><Icon name="plus" size={18} />Novi kviz</Link>
        </div>
      )}

      {quizzes && quizzes.length > 0 && (
        <>
          <Overview quizzes={quizzes} onStart={openStart} />
          <h2 className="section-title">Svi kvizovi</h2>
          <ul className="quiz-list">
            {quizzes.map((q) => (
              <QuizCard key={q.id} quiz={q} onCancel={openCancel} onStart={openStart} onFinish={setFinishTarget} />
            ))}
          </ul>
        </>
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

/** Najvažniji kviz (onaj u tijeku ili sljedeći otvoreni) s odbrojavanjem i brzim radnjama, uz kratku statistiku. */
function Overview({ quizzes, onStart }) {
  const now = useNow()
  const upcoming = quizzes
    .filter((q) => q.status === 'open' && isQuizStartable(q))
    .sort((a, b) => new Date(a.startsAt) - new Date(b.startsAt))
  const next = quizzes.find((q) => q.status === 'in_progress') ?? upcoming[0]
  const finished = quizzes.filter((q) => q.status === 'finished').length

  return (
    <div className="bento">
      {next ? (
        <article className="bento__hero">
          <div className="bento__tags">
            <span className="pill pill--glass">
              {next.status === 'in_progress' ? <><span className="live-dot" />U tijeku</> : 'Sljedeći kviz'}
            </span>
          </div>
          <h2>{next.name}</h2>
          <p className="bento__sub">
            <span><Icon name="calendar" size={15} />{formatQuizDate(next.startsAt)}</span>
            <span><Icon name="mapPin" size={15} />{next.location}</span>
          </p>
          {next.status === 'open' && <Countdown target={new Date(next.startsAt)} now={now} maxTeams={next.maxTeams} />}
          <div className="bento__actions">
            {next.status === 'in_progress' ? (
              <>
                <Link to={`/organizer/quizzes/present?quiz=${next.id}`} className="btn btn--accent"><Icon name="screen" />Prezentacija</Link>
                <Link to={`/organizer/quizzes/scores?quiz=${next.id}`} className="btn btn--glass">Bodovi</Link>
              </>
            ) : (
              <>
                <Link to={`/organizer/quizzes/qr?quiz=${next.id}`} className="btn btn--accent"><Icon name="qr" />Prikaži QR kod</Link>
                <button type="button" className="btn btn--glass" onClick={() => onStart(next)}><Icon name="play" size={16} />Pokreni</button>
              </>
            )}
          </div>
        </article>
      ) : (
        <article className="bento__hero bento__hero--empty">
          <h2>Nema zakazanih kvizova</h2>
          <p className="bento__sub">Kreiraj novi kviz i ovdje ćeš vidjeti odbrojavanje do početka.</p>
          <div className="bento__actions">
            <Link to="/organizer/quizzes/new" className="btn btn--accent"><Icon name="plus" />Novi kviz</Link>
          </div>
        </article>
      )}
      <div className="stat">
        <span className="stat__icon"><Icon name="calendar" size={22} /></span>
        <b>{upcoming.length}</b><small>nadolazećih kvizova</small>
      </div>
      <div className="stat">
        <span className="stat__icon"><Icon name="trophy" size={22} /></span>
        <b>{finished}</b><small>održanih kvizova</small>
      </div>
    </div>
  )
}

/** Trenutno vrijeme koje se osvježava svakih 30 s (za odbrojavanje). */
function useNow() {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 30_000)
    return () => clearInterval(t)
  }, [])
  return now
}

function Countdown({ target, now, maxTeams }) {
  const minutes = Math.max(0, Math.floor((target - now) / 60000))
  const days = Math.floor(minutes / 1440)
  const cells = days > 0
    ? [[days, 'dana'], [Math.floor((minutes % 1440) / 60), 'sati']]
    : [[Math.floor(minutes / 60), 'sati'], [minutes % 60, 'min']]
  return (
    <div className="countdown" aria-label={`Do početka: ${cells.map(([n, l]) => `${n} ${l}`).join(', ')}`}>
      {cells.map(([n, label]) => (
        <div key={label}><b>{String(n).padStart(2, '0')}</b><small>{label}</small></div>
      ))}
      <div><b>{maxTeams}</b><small>mjesta</small></div>
    </div>
  )
}

function QuizCard({ quiz: q, onCancel, onStart, onFinish }) {
  const inactive = q.status === 'cancelled' || q.status === 'closed'
  return (
    <li className={`quiz-card${inactive ? ' quiz-card--cancelled' : ''}`}>
      <DateTile iso={q.startsAt} />
      <div className="quiz-card__main">
        <div className="quiz-card__top">
          <strong>{q.name}</strong>
          <span className={`badge badge--${q.status}`}>{quizStatusLabel(q.status)}</span>
        </div>
        <div className="quiz-card__meta">
          <span><Icon name="clock" size={14} /><span className="sr-only">{formatQuizDate(q.startsAt)}</span><span aria-hidden="true">{formatTime(q.startsAt)}</span></span>
          <span><Icon name="mapPin" size={14} />{q.location}</span>
          <span><Icon name="users" size={14} />do {q.maxTeams} timova</span>
        </div>
        {q.description && <p className="quiz-card__desc">{q.description}</p>}
        <div className="quiz-card__actions">
          {isQuizStartable(q) && (
            <button type="button" className="btn btn--small" onClick={() => onStart(q)}>Pokreni kviz</button>
          )}
          {isQuizStartable(q) && (
            <Link to={`/organizer/quizzes/qr?quiz=${q.id}`} className="btn btn--small btn--dark">QR kod</Link>
          )}
          {q.status === 'in_progress' && (
            <Link to={`/organizer/quizzes/present?quiz=${q.id}`} className="btn btn--small">Prezentacija</Link>
          )}
          {q.status === 'in_progress' && (
            <button type="button" className="btn btn--small btn--dark" onClick={() => onFinish(q)}>Završi kviz</button>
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
      </div>
    </li>
  )
}
