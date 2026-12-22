import { useEffect, useState } from 'react'
import { getScoreSheet, saveScore, ApiError } from '../api.js'
import { Link, navigate, useLocation } from '../router.jsx'
import FinishQuizDialog from '../components/FinishQuizDialog.jsx'

const formError = (err, fallback) =>
  (err instanceof ApiError && (err.fieldErrors.points || err.fieldErrors.form)) || fallback
// Statusi u kojima backend odbija unos bodova, s razlogom za opis tablice.
const LOCKED = { cancelled: 'kviz je otkazan', closed: 'kviz je zatvoren', finished: 'kviz je završen' }
const formatPoints = (n) => Number(n).toLocaleString('hr-HR', { maximumFractionDigits: 2 })

// Evidencija bodova: organizator upisuje bodove svakog prijavljenog tima po pitanju. Kviz se bira s ?quiz=<id>.
export default function ScoresPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [sheet, setSheet] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [finishing, setFinishing] = useState(false)

  useEffect(() => {
    setSheet(null)
    setError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setError('Kviz ne postoji')
      return
    }
    getScoreSheet(quizId)
      .then(setSheet)
      .catch((err) => setError(formError(err, 'Bodovi trenutno nisu dostupni.')))
  }, [quizId])

  if (error) {
    return (
      <section>
        <h1>Bodovi</h1>
        <p className="panel__error">{error}</p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!sheet) return <p className="panel__note">Učitavam…</p>

  // Backend vraća cijelu tablicu, jer novi bodovi jednog tima mogu promijeniti mjesto i drugim timovima.
  const onSaved = (updated, team, question) => {
    setSheet(updated)
    const row = updated.teams.find((t) => t.registrationId === team.registrationId)
    setNotice(`Spremljeno: ${row.teamName}, pitanje ${question.position}. `
      + `Ukupno ${formatPoints(row.total)}, trenutno ${row.rank}. mjesto.`)
  }

  return (
    <section className="scores">
      <header className="page-hero">
        <p className="eyebrow">{sheet.quizName}</p>
        <h1><em>Bodovi</em> timova</h1>
      </header>
      <p className="panel__note">
        Upiši bodove (broj veći ili jednak 0, najviše dvije decimale). Bodovi se spremaju čim napustiš polje.
      </p>
      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>

      <ScoreTable sheet={sheet} quizId={quizId} onSaved={onSaved} />
      {sheet.quizStatus === 'finished' && (
        <p><Link to={`/quizzes/standings?quiz=${sheet.quizId}`} className="btn">Konačni poredak</Link></p>
      )}
      {sheet.quizStatus === 'in_progress' && (
        <p><button type="button" className="btn" onClick={() => setFinishing(true)}>Završi kviz</button></p>
      )}
      {finishing && (
        <FinishQuizDialog quiz={{ id: sheet.quizId, name: sheet.quizName }} onClose={() => setFinishing(false)}
                          onFinished={() => navigate(`/quizzes/standings?quiz=${sheet.quizId}&finished=1`)} />
      )}

      <Link to="/organizer" className="link">← Moji kvizovi</Link>
    </section>
  )
}

function ScoreTable({ sheet, quizId, onSaved }) {
  if (sheet.questions.length === 0) {
    return (
      <p className="panel__note">
        Kviz još nema pitanja. <Link to={`/organizer/quizzes/questions?quiz=${quizId}`} className="link">Dodaj pitanja</Link>
      </p>
    )
  }
  if (sheet.teams.length === 0) return <p className="panel__note">Na kviz još nije prijavljen nijedan tim.</p>

  const lockedReason = LOCKED[sheet.quizStatus]
  const readOnly = Boolean(lockedReason)
  return (
    <div className="score-table__wrap" tabIndex={0} role="region" aria-labelledby="score-caption">
      <table className="score-table">
        <caption id="score-caption">
          Bodovi timova po pitanjima{readOnly ? ` (${lockedReason}, unos nije moguć)` : ''}
        </caption>
        <thead>
          <tr>
            <th scope="col">Tim</th>
            {sheet.questions.map((q) => (
              <th key={q.id} scope="col" title={q.text}>P{q.position}</th>
            ))}
            <th scope="col" className="score-table__total">Ukupno</th>
            <th scope="col" className="score-table__rank">Mjesto</th>
          </tr>
        </thead>
        <tbody>
          {sheet.teams.map((team) => (
            <tr key={team.registrationId}>
              <th scope="row">{team.teamName}</th>
              {sheet.questions.map((q) => (
                <td key={q.id}>
                  <ScoreCell quizId={quizId} team={team} question={q} readOnly={readOnly} onSaved={onSaved} />
                </td>
              ))}
              <td className="score-table__total">{formatPoints(team.total)}</td>
              <td className="score-table__rank">{team.rank}.</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function ScoreCell({ quizId, team, question, readOnly, onSaved }) {
  const saved = team.points[question.id]
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const errorId = `score-error-${team.registrationId}-${question.id}`

  const commit = async (input) => {
    // badInput (npr. upisan tekst) daje prazan value, pa se valjanost provjerava prije praznog polja.
    if (!input.validity.valid) {
      setError('Samo brojevi ≥ 0, najviše dvije decimale')
      return
    }
    if (input.value === '' && saved !== undefined) {
      input.value = saved
      setError('Bodovi se ne brišu – upiši 0 ako tim nema bodova')
      return
    }
    if (input.value === '' || Number(input.value) === Number(saved)) {
      setError(null)
      return
    }
    setBusy(true)
    try {
      onSaved(await saveScore(quizId, team.registrationId, question.id, Number(input.value)), team, question)
      setError(null)
    } catch (err) {
      setError(formError(err, 'Spremanje nije uspjelo. Pokušaj ponovno.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="score-cell">
      <input
        type="number" inputMode="decimal" min="0" max="9999.99" step="0.01"
        defaultValue={saved ?? ''} disabled={readOnly} readOnly={busy}
        aria-label={`${team.teamName}, pitanje ${question.position}`}
        aria-invalid={error ? 'true' : 'false'} aria-describedby={error ? errorId : undefined}
        onBlur={(e) => commit(e.target)}
        onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
      />
      {error && <span id={errorId} className="score-cell__error">{error}</span>}
    </div>
  )
}
