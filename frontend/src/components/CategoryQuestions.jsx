import { useEffect, useRef, useState } from 'react'
import { getCategoryQuestions, copyQuestion, ApiError } from '../api.js'
import DifficultyBadge from './DifficultyBadge.jsx'
import { matchesDifficulty, sortByDifficulty } from '../quiz.js'

/**
 * Padajući popis pitanja jedne kategorije (izvorni <details>): pitanje, točan odgovor i "Dodaj u svoj kviz".
 * Pitanja se dohvaćaju pri otvaranju i ponovno kad se kategorija promijeni (naziv ili broj pitanja) dok je
 * popis otvoren, pa uvijek odgovaraju stanju. `targets` su organizatorovi kvizovi u koje se još smije dodavati.
 * `difficulty` i `order` (filtar i redoslijed po težini) bira stranica, zajednički za sve kategorije.
 */
export default function CategoryQuestions({ category, targets, onCopied, difficulty, order }) {
  const detailsRef = useRef(null)
  const [open, setOpen] = useState(false)
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    if (!open) return
    let current = true
    setError(null)
    getCategoryQuestions(category.id)
      .then((d) => current && setData(d))
      .catch(() => current && setError('Pitanja trenutno nisu dostupna.'))
    // Odgovor za prethodno stanje kategorije ne smije prebrisati noviji.
    return () => { current = false }
  }, [open, category.id, category.name, category.questionCount])

  function close() {
    detailsRef.current.open = false
    detailsRef.current.querySelector('summary').focus()
  }

  return (
    // Isti `name` na svim popisima: preglednik zatvara otvoreni kad se otvori drugi (isključivi accordion).
    <details ref={detailsRef} name="category-questions" className="category-questions"
             onToggle={(e) => setOpen(e.currentTarget.open)}>
      <summary>Pitanja u kategoriji „{category.name}“</summary>
      <div className="category-questions__body">
        {error && <p className="panel__error">{error}</p>}
        {!error && !data && <p className="panel__note">Učitavam pitanja…</p>}
        {data && <QuestionList questions={data.questions} difficulty={difficulty} order={order}
                               targets={targets} onCopied={onCopied} />}
        <button type="button" className="btn btn--small btn--ghost" onClick={close}>Zatvori popis</button>
      </div>
    </details>
  )
}

/** Pitanja kategorije filtrirana i poredana po odabranoj težini. */
function QuestionList({ questions, difficulty, order, targets, onCopied }) {
  if (questions.length === 0) return <p className="panel__note">U ovoj kategoriji još nema pitanja.</p>
  const shown = sortByDifficulty(questions.filter((q) => matchesDifficulty(q, difficulty)), order)
  if (shown.length === 0) return <p className="panel__note">U ovoj kategoriji nema pitanja odabrane težine.</p>
  return (
    <ul className="category-questions__list">
      {shown.map((q) => <QuestionRow key={q.id} question={q} targets={targets} onCopied={onCopied} />)}
    </ul>
  )
}

/**
 * Jedno pitanje: tekst, oznake, točan odgovor i "Dodaj u svoj kviz". Uz `question.categoryName`
 * (popisi svih pitanja) prikazuje se i kategorija.
 */
export function QuestionRow({ question, targets, onCopied }) {
  const [picking, setPicking] = useState(false)
  const [message, setMessage] = useState(null)

  function done(text) {
    setPicking(false)
    setMessage(text)
  }

  return (
    <li className="category-questions__item">
      <div className="category-questions__qa">
        <span className="category-questions__text">
          {question.text}{' '}
          {question.categoryName && <span className="badge badge--category">{question.categoryName}</span>}{' '}
          <DifficultyBadge value={question.difficulty} />
        </span>
        <span className="category-questions__answer">Točan odgovor: <strong>{question.correctAnswer}</strong></span>
      </div>
      {!picking && (
        <button type="button" className="btn btn--small btn--ghost" aria-label={`Dodaj u svoj kviz: ${question.text}`}
                onClick={() => { setMessage(null); setPicking(true) }}>
          Dodaj u svoj kviz
        </button>
      )}
      {picking && (
        <CopyForm question={question} targets={targets} onCancel={() => setPicking(false)}
                  onDone={(saved, quiz) => { done(`Dodano u „${quiz.name}“ kao pitanje ${saved.position}.`); onCopied() }} />
      )}
      <div role="status" className="category-questions__status">
        {message && <p className="auth__success">{message}</p>}
      </div>
    </li>
  )
}

/** Izbor kviza u koji se pitanje kopira; nudi samo kvizove koji su još otvoreni za izmjene. */
function CopyForm({ question, targets, onCancel, onDone }) {
  const [quizId, setQuizId] = useState(targets[0] ? String(targets[0].id) : '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const selectId = `copy-target-${question.id}`

  if (targets.length === 0) {
    return (
      <div className="category-questions__copy">
        <p className="panel__note">Nemaš kviz u koji se još mogu dodavati pitanja.</p>
        <button type="button" className="btn btn--small btn--ghost" onClick={onCancel}>U redu</button>
      </div>
    )
  }

  async function onSubmit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const saved = await copyQuestion(Number(quizId), question.id)
      onDone(saved, targets.find((t) => String(t.id) === quizId))
    } catch (err) {
      setError(err instanceof ApiError && err.fieldErrors.form ? err.fieldErrors.form : 'Pitanje trenutno nije moguće dodati.')
      setBusy(false)
    }
  }

  return (
    <form className="category-questions__copy" onSubmit={onSubmit}>
      <label className="field__label" htmlFor={selectId}>U koji kviz?</label>
      <div className="field__control">
        <select id={selectId} value={quizId} onChange={(e) => setQuizId(e.target.value)}>
          {targets.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
        </select>
      </div>
      <button type="submit" className="btn btn--small" disabled={busy}>{busy ? 'Dodajem…' : 'Dodaj'}</button>
      <button type="button" className="btn btn--small btn--ghost" onClick={onCancel} disabled={busy}>Odustani</button>
      {error && <p className="field__error" role="alert">{error}</p>}
    </form>
  )
}
