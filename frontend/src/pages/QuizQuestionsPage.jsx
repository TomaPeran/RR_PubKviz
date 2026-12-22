import { useEffect, useState } from 'react'
import { getQuizQuestions, getCategories, deleteQuestion, ApiError } from '../api.js'
import { Link, useLocation } from '../router.jsx'
import {
  quizStatusLabel, formatQuizDate, isQuizEditable, DIFFICULTIES, NO_DIFFICULTY, DIFFICULTY_ORDERS,
  matchesDifficulty, sortByDifficulty,
} from '../quiz.js'
import QuestionForm, { LETTERS } from '../components/QuestionForm.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import AnswerMask, { maskAnswer } from '../components/AnswerMask.jsx'
import DifficultyBadge from '../components/DifficultyBadge.jsx'

const formError = (err, fallback) =>
  err instanceof ApiError && err.fieldErrors.form ? err.fieldErrors.form : fallback

/**
 * Pitanja iz odabrane kategorije i težine (prazno = sve) čiji tekst ili neki od odgovora sadrži upit
 * (bez obzira na velika i mala slova). Kategorija i težina filtriraju se neovisno jedna o drugoj.
 */
function matching(questions, query, categoryId, difficulty) {
  const q = query.trim().toLocaleLowerCase('hr')
  return questions.filter((question) =>
    (!categoryId || String(question.categoryId) === categoryId) &&
    matchesDifficulty(question, difficulty) &&
    (!q || [question.text, ...question.answers, question.textAnswer ?? '']
      .some((t) => t.toLocaleLowerCase('hr').includes(q))))
}

const ORDERS = [{ value: '', label: 'Redni broj' }, ...DIFFICULTY_ORDERS]

// Stranica samo za Organizatora: forma za pitanje na vrhu, ispod pretraga, kazalo i popis pitanja.
export default function QuizQuestionsPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [data, setData] = useState(null)
  const [categories, setCategories] = useState([])
  const [loadError, setLoadError] = useState(null)
  const [editing, setEditing] = useState(null)
  const [notice, setNotice] = useState(null)

  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState(null)

  useEffect(() => {
    setData(null)
    setLoadError(null)
    if (!/^\d+$/.test(quizId ?? '')) {
      setLoadError('Kviz ne postoji')
      return
    }
    Promise.all([getQuizQuestions(quizId), getCategories()])
      .then(([questionsData, categoryList]) => { setData(questionsData); setCategories(categoryList) })
      .catch((err) => setLoadError(formError(err, 'Pitanja trenutno nisu dostupna.')))
  }, [quizId])

  if (loadError) {
    return (
      <section>
        <h1>Pitanja</h1>
        <p className="panel__error">{loadError}</p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!data) return <p className="panel__note">Učitavam…</p>

  const { quiz, questions } = data
  const editable = isQuizEditable(quiz)

  function onSaved(saved) {
    const wasEdit = editing !== null
    setData((d) => ({
      ...d,
      questions: wasEdit ? d.questions.map((q) => (q.id === saved.id ? saved : q)) : [...d.questions, saved],
    }))
    setEditing(null)
    setNotice(wasEdit ? `Pitanje ${saved.position} je spremljeno.` : `Pitanje ${saved.position} je dodano.`)
  }

  function startEdit(question) {
    setNotice(null)
    setEditing(question)
  }

  function openDelete(question) {
    setNotice(null)
    setDeleteError(null)
    setDeleteTarget(question)
  }

  async function confirmDelete() {
    setDeleting(true)
    setDeleteError(null)
    try {
      await deleteQuestion(quiz.id, deleteTarget.id)
      const removed = deleteTarget
      // Isto kao backend: pitanja iza obrisanog pomiču se za jedno mjesto naprijed.
      setData((d) => ({
        ...d,
        questions: d.questions
          .filter((q) => q.id !== removed.id)
          .map((q) => (q.position > removed.position ? { ...q, position: q.position - 1 } : q)),
      }))
      if (editing?.id === removed.id) setEditing(null)
      setNotice(`Pitanje ${removed.position} je obrisano.`)
      setDeleteTarget(null)
    } catch (err) {
      setDeleteError(formError(err, 'Brisanje trenutno nije moguće. Pokušaj ponovno.'))
    } finally {
      setDeleting(false)
    }
  }

  return (
    <section>
      <header className="page-hero">
        <p className="eyebrow">{quiz.name}</p>
        <h1><em>Pitanja</em> kviza</h1>
        <p className="questions__meta">
          <span className={`badge badge--${quiz.status}`}>{quizStatusLabel(quiz.status)}</span>
          <span>{formatQuizDate(quiz.startsAt)}</span>
          <span>{quiz.location}</span>
        </p>
      </header>

      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>

      {editable ? (
        <>
          <QuestionForm key={editing?.id ?? 'new'} quizId={quiz.id} categories={categories} editing={editing}
                        onSaved={onSaved} onCancelEdit={() => setEditing(null)} />
          <p className="panel__note">
            Nema prave kategorije? <Link to="/organizer/categories" className="link">Uredi kategorije</Link>
          </p>
        </>
      ) : (
        <p className="questions__locked">Pitanja se mogu mijenjati samo dok je kviz otvoren za prijave.</p>
      )}

      <h2 className="questions__title">Pitanja u kvizu <span className="questions__count">{questions.length}</span></h2>

      {questions.length === 0 ? (
        <p className="panel__note">Kviz još nema pitanja.</p>
      ) : (
        <QuestionList questions={questions} categories={categories} editable={editable} editingId={editing?.id}
                      onEdit={startEdit} onDelete={openDelete} />
      )}

      <Link to="/organizer" className="link">← Moji kvizovi</Link>

      {deleteTarget && (
        <ConfirmDialog
          title="Obrisati pitanje?"
          confirmLabel="Da, obriši"
          cancelLabel="Ne, zadrži"
          busyLabel="Brišem…"
          delaySeconds={2}
          busy={deleting}
          error={deleteError}
          onConfirm={confirmDelete}
          onCancel={() => setDeleteTarget(null)}
        >
          <p>Pitanje {deleteTarget.position}: <strong>{deleteTarget.text}</strong></p>
          <p>Pitanje i njegovi odgovori bit će trajno obrisani.</p>
        </ConfirmDialog>
      )}
    </section>
  )
}

/** Jedna najava za čitač zaslona po promjeni pretrage, filtra ili redoslijeda (ne po svakom pomaknutom pitanju). */
function resultSummary(count, total, filtered, order) {
  const parts = []
  if (filtered) parts.push(`Pronađeno ${count} od ${total}`)
  if (order) parts.push(`poredano: ${ORDERS.find((o) => o.value === order).label.toLowerCase()}`)
  return parts.join(', ')
}

/** Pretraga i filtri, kazalo s brojevima pitanja (skok na pitanje) i popis pitanja. */
function QuestionList({ questions, categories, editable, editingId, onEdit, onDelete }) {
  const [query, setQuery] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [difficulty, setDifficulty] = useState('')
  const [order, setOrder] = useState('')
  const shown = sortByDifficulty(matching(questions, query, categoryId, difficulty), order)
  const filtered = query.trim() || categoryId || difficulty
  // U filtru samo kategorije koje pitanja ovog kviza stvarno koriste.
  const used = categories.filter((c) => questions.some((q) => q.categoryId === c.id))

  return (
    <>
      <search className="questions__search">
        <label className="field__label" htmlFor="question-search">Pretraži pitanja i odgovore</label>
        <div className="field__control">
          <input id="question-search" type="search" value={query} onChange={(e) => setQuery(e.target.value)}
                 autoComplete="off" aria-describedby="question-search-count" />
        </div>
        <span className="field__hint" id="question-search-count" aria-live="polite">
          {resultSummary(shown.length, questions.length, filtered, order)}
        </span>
        <div className="questions__filters">
          <div className="field">
            <label className="field__label" htmlFor="question-category">Kategorija</label>
            <div className="field__control">
              <select id="question-category" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
                <option value="">Sve kategorije</option>
                {used.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </div>
          </div>
          <div className="field">
            <label className="field__label" htmlFor="question-difficulty">Težina</label>
            <div className="field__control">
              <select id="question-difficulty" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
                <option value="">Sve težine</option>
                {DIFFICULTIES.map((d) => <option key={d.value} value={d.value}>{d.label}</option>)}
                <option value={NO_DIFFICULTY}>Nije određena</option>
              </select>
            </div>
          </div>
          <div className="field">
            <label className="field__label" htmlFor="question-order">Poredaj po</label>
            <div className="field__control">
              <select id="question-order" value={order} onChange={(e) => setOrder(e.target.value)}>
                {ORDERS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
              </select>
            </div>
          </div>
        </div>
      </search>

      {shown.length === 0 && <p className="panel__note">Nijedno pitanje ne odgovara pretrazi i filtrima.</p>}
      {shown.length > 0 && (
        <nav className="question-index" aria-label="Kazalo pitanja">
          {shown.map((q) => (
            <a key={q.id} href={`#question-${q.id}`} title={q.text}>{q.position}</a>
          ))}
        </nav>
      )}

      <ol className="question-list" aria-label="Pitanja">
        {shown.map((q) => (
          <QuestionItem key={q.id} question={q} editable={editable} beingEdited={editingId === q.id}
                        onEdit={onEdit} onDelete={onDelete} />
        ))}
      </ol>
    </>
  )
}

function QuestionItem({ question, editable, beingEdited, onEdit, onDelete }) {
  return (
    <li className={`question-card${beingEdited ? ' question-card--editing' : ''}`}
        id={`question-${question.id}`} value={question.position}>
      <span className="question-card__num" aria-hidden="true">{question.position}</span>
      <div className="question-card__body">
        <div className="question-card__tags">
          <span className="badge badge--category">{question.categoryName}</span>
          <DifficultyBadge value={question.difficulty} />
          {question.type === 'text' && <span className="badge">Upis odgovora</span>}
        </div>
        <strong className="question-card__text">{question.text}</strong>
        {question.type === 'text' ? (
          <p className="question-card__text-answer">
            <span className="question-card__chip question-card__chip--correct">
              {question.textAnswer}<span className="question-card__mark"> ✓ točan</span>
            </span>
            <span className="question-card__masked">natjecatelji vide <AnswerMask mask={maskAnswer(question.textAnswer)} /></span>
          </p>
        ) : (
          <ul className="question-card__answers">
            {question.answers.map((a, i) => {
              const correct = i === question.correctAnswer
              return (
                <li key={i} className={`question-card__chip${correct ? ' question-card__chip--correct' : ''}`}>
                  <span className="question-card__letter">{LETTERS[i]}</span>
                  <span>{a}</span>
                  {correct && <span className="question-card__mark"> ✓ točan</span>}
                </li>
              )
            })}
          </ul>
        )}
      </div>
      {editable && (
        <div className="question-card__actions">
          <button type="button" className="btn btn--small btn--ghost" onClick={() => onEdit(question)}>
            Uredi
          </button>
          <button type="button" className="btn btn--small btn--outline-danger" onClick={() => onDelete(question)}>
            Obriši
          </button>
        </div>
      )}
    </li>
  )
}
