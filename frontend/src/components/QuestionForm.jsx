import { useEffect, useRef, useState } from 'react'
import { addQuestion, updateQuestion, ApiError } from '../api.js'
import AnswerMask, { maskAnswer } from './AnswerMask.jsx'
import { DIFFICULTIES } from '../quiz.js'

export const LETTERS = ['A', 'B', 'C', 'D']
// Težina '' znači "nije određena" (na backend ide kao null).
const EMPTY = {
  type: 'choice', text: '', answers: ['', '', '', ''], correctAnswer: null, textAnswer: '', categoryId: '', difficulty: '',
}

// Iste provjere kao na backendu (QuestionRequest.java), da korisnik grešku vidi odmah.
// Greške odgovora su pod ključevima "answers[0]"…"answers[3]", kao što ih vraća backend.
export function validate(v) {
  const e = {}
  if (!v.text.trim()) e.text = 'Tekst pitanja je obavezan'
  if (!v.categoryId) e.categoryId = 'Odaberi kategoriju'
  return { ...e, ...(v.type === 'text' ? validateText(v) : validateChoice(v)) }
}

function validateChoice(v) {
  const e = {}
  v.answers.forEach((a, i) => {
    if (!a.trim()) e[`answers[${i}]`] = 'Odgovor je obavezan'
  })
  const filled = v.answers.map((a) => a.trim().toLowerCase()).filter(Boolean)
  if (new Set(filled).size !== filled.length) e.answers = 'Ponuđeni odgovori moraju biti različiti'
  if (v.correctAnswer === null) e.correctAnswer = 'Označi točan odgovor'
  return e
}

function validateText(v) {
  if (!v.textAnswer.trim()) return { textAnswer: 'Upiši točan odgovor' }
  if (!/[\p{L}\p{N}]/u.test(v.textAnswer)) return { textAnswer: 'Točan odgovor mora sadržavati barem jedno slovo ili broj' }
  return {}
}

/** Vrijednosti forme za postojeće pitanje; pitanje s upisom nema ponuđenih odgovora, pa kreće s praznima. */
function initialValues(q) {
  if (!q) return EMPTY
  const text = q.type === 'text'
  return {
    type: text ? 'text' : 'choice',
    text: q.text,
    answers: text ? EMPTY.answers : q.answers,
    correctAnswer: text ? null : q.correctAnswer,
    textAnswer: q.textAnswer ?? '',
    categoryId: String(q.categoryId),
    difficulty: q.difficulty ?? '',
  }
}

/** Tijelo zahtjeva: šalju se samo polja koja pripadaju odabranom tipu. */
function payload(v) {
  const base = { type: v.type, text: v.text, categoryId: Number(v.categoryId), difficulty: v.difficulty || null }
  return v.type === 'text'
    ? { ...base, textAnswer: v.textAnswer }
    : { ...base, answers: v.answers, correctAnswer: v.correctAnswer }
}

/**
 * Forma za novo pitanje, ili za izmjenu pitanja `editing` ako je zadano.
 * Za prelazak na drugo pitanje roditelj mijenja `key`, pa forma kreće s novim vrijednostima.
 */
export default function QuestionForm({ quizId, categories, editing, onSaved, onCancelEdit }) {
  const [values, setValues] = useState(() => initialValues(editing))
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const textRef = useRef(null)

  useEffect(() => {
    if (editing) textRef.current.focus()
  }, [editing])

  function set(field, value, ...errorKeys) {
    setValues((v) => ({ ...v, [field]: value }))
    setErrors((er) => {
      const next = { ...er }
      ;[field, ...errorKeys].forEach((k) => delete next[k])
      return next
    })
  }

  function onAnswer(i, value) {
    set('answers', values.answers.map((a, j) => (j === i ? value : a)), `answers[${i}]`)
  }

  async function onSubmit(e) {
    e.preventDefault()
    setFormError(null)
    const found = validate(values)
    setErrors(found)
    if (Object.keys(found).length) {
      focusFirstError(e.currentTarget, found)
      return
    }

    setSubmitting(true)
    try {
      const saved = editing
        ? await updateQuestion(quizId, editing.id, payload(values))
        : await addQuestion(quizId, payload(values))
      // Nakon dodavanja kategorija, tip i težina ostaju – pitanja se obično dodaju po nekoliko istih.
      if (!editing) setValues({ ...EMPTY, type: values.type, categoryId: values.categoryId, difficulty: values.difficulty })
      onSaved(saved)
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.fieldErrors).length) {
        const { form, ...rest } = err.fieldErrors
        setErrors(rest)
        if (form) setFormError(form)
      } else {
        setFormError('Pitanje trenutno nije moguće spremiti. Pokušaj ponovno.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="quiz-form question-form" onSubmit={onSubmit} noValidate aria-labelledby="question-form-title">
      <h2 id="question-form-title">{editing ? `Uredi pitanje ${editing.position}` : 'Novo pitanje'}</h2>
      {formError && <p className="auth__error" role="alert">{formError}</p>}

      <div className="field">
        <label className="field__label" htmlFor="text">Tekst pitanja</label>
        <div className="field__control">
          <textarea id="text" name="text" rows={2} maxLength={1000} required ref={textRef}
                    aria-invalid={!!errors.text} aria-describedby={errors.text ? 'text-error' : undefined}
                    value={values.text} onChange={(e) => set('text', e.target.value)} />
        </div>
        {errors.text && <span className="field__error" id="text-error">{errors.text}</span>}
      </div>

      <div className="field">
        <label className="field__label" htmlFor="categoryId">Kategorija</label>
        <div className="field__control">
          <select id="categoryId" name="categoryId" required value={values.categoryId}
                  onChange={(e) => set('categoryId', e.target.value)}
                  aria-invalid={!!errors.categoryId}
                  aria-describedby={errors.categoryId ? 'categoryId-error' : undefined}>
            <option value="">— odaberi kategoriju —</option>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </div>
        {errors.categoryId && <span className="field__error" id="categoryId-error">{errors.categoryId}</span>}
      </div>

      <DifficultyPicker value={values.difficulty} error={errors.difficulty}
                        onChange={(difficulty) => set('difficulty', difficulty)} />

      <TypePicker value={values.type} onChange={(type) => set('type', type)} />

      {values.type === 'text'
        ? <TextAnswerField value={values.textAnswer} error={errors.textAnswer}
                           onChange={(v) => set('textAnswer', v)} />
        : <ChoiceAnswers values={values} errors={errors} onAnswer={onAnswer}
                         onCorrect={(i) => set('correctAnswer', i)} />}

      <FormActions editing={!!editing} submitting={submitting} onCancelEdit={onCancelEdit} />
    </form>
  )
}

function FormActions({ editing, submitting, onCancelEdit }) {
  const label = editing ? 'Spremi izmjene' : 'Dodaj pitanje'
  return (
    <div className="quiz-form__actions">
      <button type="submit" className="btn" disabled={submitting}>{submitting ? 'Spremam…' : label}</button>
      {editing && (
        <button type="button" className="btn btn--ghost" onClick={onCancelEdit} disabled={submitting}>
          Odustani
        </button>
      )}
    </div>
  )
}

const TYPES = [
  { value: 'choice', label: 'Ponuđeni odgovori', hint: 'Natjecatelji biraju jedan od četiri odgovora (A–D).' },
  { value: 'text', label: 'Upis odgovora', hint: 'Natjecatelji sami upisuju odgovor; vide samo crtice za slova.' },
]

function TypePicker({ value, onChange }) {
  return (
    <fieldset className="question-type">
      <legend className="field__label">Tip pitanja</legend>
      {TYPES.map((t) => (
        <label key={t.value} className="question-type__option">
          <input type="radio" name="questionType" value={t.value} checked={value === t.value}
                 onChange={() => onChange(t.value)} />
          <span>
            <strong>{t.label}</strong>
            <span className="field__hint">{t.hint}</span>
          </span>
        </label>
      ))}
    </fieldset>
  )
}

// "Nije određena" je i opcija, jer se odabrani radio gumb inače ne može poništiti.
const DIFFICULTY_OPTIONS = [...DIFFICULTIES, { value: '', label: 'Nije određena' }]

function DifficultyPicker({ value, error, onChange }) {
  return (
    <fieldset className="question-type question-difficulty"
              aria-describedby={error ? 'difficulty-error' : undefined}>
      <legend className="field__label">Težina pitanja</legend>
      {DIFFICULTY_OPTIONS.map((d) => (
        <label key={d.value} className="question-type__option">
          <input type="radio" name="difficulty" value={d.value} checked={value === d.value}
                 aria-invalid={!!error} onChange={() => onChange(d.value)} />
          <span>{d.label}</span>
        </label>
      ))}
      {error && <span className="field__error" id="difficulty-error">{error}</span>}
    </fieldset>
  )
}

function ChoiceAnswers({ values, errors, onAnswer, onCorrect }) {
  return (
    <fieldset className="answers" aria-describedby="answers-hint">
      <legend className="field__label">Ponuđeni odgovori</legend>
      <span className="field__hint" id="answers-hint">Upiši četiri odgovora i označi točan.</span>
      {values.answers.map((a, i) => (
        <AnswerRow key={i} index={i} value={a} correct={values.correctAnswer === i}
                   error={errors[`answers[${i}]`]} onChange={onAnswer} onCorrect={onCorrect} />
      ))}
      {errors.answers && <span className="field__error">{errors.answers}</span>}
      {errors.correctAnswer && <span className="field__error">{errors.correctAnswer}</span>}
    </fieldset>
  )
}

function TextAnswerField({ value, error, onChange }) {
  const mask = maskAnswer(value)
  return (
    <div className="field">
      <label className="field__label" htmlFor="textAnswer">Točan odgovor</label>
      <div className="field__control">
        <input id="textAnswer" name="textAnswer" maxLength={100} required autoComplete="off" value={value}
               aria-invalid={!!error} aria-describedby={`textAnswer-hint${error ? ' textAnswer-error' : ''}`}
               onChange={(e) => onChange(e.target.value)} />
      </div>
      <span className="field__hint" id="textAnswer-hint">
        Natjecatelji ga ne vide. Pri provjeri se ne razlikuju velika i mala slova ni kvačice (č = c).
      </span>
      {error && <span className="field__error" id="textAnswer-error">{error}</span>}
      {mask.includes('_') && (
        <p className="question-form__mask">Natjecatelji vide: <AnswerMask mask={mask} /></p>
      )}
    </div>
  )
}

function AnswerRow({ index, value, correct, error, onChange, onCorrect }) {
  const id = `answer-${index}`
  return (
    <div className="answer-row">
      <label className="answer-row__letter" htmlFor={id}>{LETTERS[index]}</label>
      <div className="field__control">
        <input id={id} name={id} maxLength={500} required value={value}
               aria-invalid={!!error} aria-describedby={error ? `${id}-error` : undefined}
               onChange={(e) => onChange(index, e.target.value)} />
      </div>
      <label className="answer-row__correct">
        <input type="radio" name="correctAnswer" checked={correct} onChange={() => onCorrect(index)}
               aria-label={`Točan odgovor ${LETTERS[index]}`} />
        Točan
      </label>
      {error && <span className="field__error answer-row__error" id={`${id}-error`}>{error}</span>}
    </div>
  )
}

/** Fokus na prvo polje s greškom; ako su samo odgovori isti, na prvi odgovor, inače na izbor točnog odgovora. */
function focusFirstError(form, errors) {
  requestAnimationFrame(() => {
    const target = form.querySelector('[aria-invalid="true"]')
      ?? form.querySelector(errors.answers ? '#answer-0' : 'input[name="correctAnswer"]')
    target?.focus()
  })
}
