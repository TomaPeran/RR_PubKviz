import { useEffect, useRef, useState } from 'react'
import { addQuestion, updateQuestion, ApiError } from '../api.js'

export const LETTERS = ['A', 'B', 'C', 'D']
const EMPTY = { text: '', answers: ['', '', '', ''], correctAnswer: null, categoryId: '' }

// Iste provjere kao na backendu (QuestionRequest.java), da korisnik grešku vidi odmah.
// Greške odgovora su pod ključevima "answers[0]"…"answers[3]", kao što ih vraća backend.
export function validate(v) {
  const e = {}
  if (!v.text.trim()) e.text = 'Tekst pitanja je obavezan'
  v.answers.forEach((a, i) => {
    if (!a.trim()) e[`answers[${i}]`] = 'Odgovor je obavezan'
  })
  const filled = v.answers.map((a) => a.trim().toLowerCase()).filter(Boolean)
  if (new Set(filled).size !== filled.length) e.answers = 'Ponuđeni odgovori moraju biti različiti'
  if (v.correctAnswer === null) e.correctAnswer = 'Označi točan odgovor'
  if (!v.categoryId) e.categoryId = 'Odaberi kategoriju'
  return e
}

/**
 * Forma za novo pitanje, ili za izmjenu pitanja `editing` ako je zadano.
 * Za prelazak na drugo pitanje roditelj mijenja `key`, pa forma kreće s novim vrijednostima.
 */
export default function QuestionForm({ quizId, categories, editing, onSaved, onCancelEdit }) {
  const [values, setValues] = useState(() => editing
    ? { text: editing.text, answers: editing.answers, correctAnswer: editing.correctAnswer,
        categoryId: String(editing.categoryId) }
    : EMPTY)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const textRef = useRef(null)

  useEffect(() => {
    if (editing) textRef.current.focus()
  }, [editing])

  function clear(...keys) {
    setErrors((er) => {
      const next = { ...er }
      keys.forEach((k) => delete next[k])
      return next
    })
  }

  function onText(e) {
    setValues((v) => ({ ...v, text: e.target.value }))
    clear('text')
  }

  function onAnswer(i, value) {
    setValues((v) => ({ ...v, answers: v.answers.map((a, j) => (j === i ? value : a)) }))
    clear(`answers[${i}]`, 'answers')
  }

  function onCategory(e) {
    setValues((v) => ({ ...v, categoryId: e.target.value }))
    clear('categoryId')
  }

  function onCorrect(i) {
    setValues((v) => ({ ...v, correctAnswer: i }))
    clear('correctAnswer')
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
      const data = { ...values, categoryId: Number(values.categoryId) }
      const saved = editing
        ? await updateQuestion(quizId, editing.id, data)
        : await addQuestion(quizId, data)
      // Nakon dodavanja kategorija ostaje odabrana – pitanja se obično dodaju po nekoliko iz iste kategorije.
      if (!editing) setValues({ ...EMPTY, categoryId: values.categoryId })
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
                    value={values.text} onChange={onText} />
        </div>
        {errors.text && <span className="field__error" id="text-error">{errors.text}</span>}
      </div>

      <div className="field">
        <label className="field__label" htmlFor="categoryId">Kategorija</label>
        <div className="field__control">
          <select id="categoryId" name="categoryId" required value={values.categoryId} onChange={onCategory}
                  aria-invalid={!!errors.categoryId}
                  aria-describedby={errors.categoryId ? 'categoryId-error' : undefined}>
            <option value="">— odaberi kategoriju —</option>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </div>
        {errors.categoryId && <span className="field__error" id="categoryId-error">{errors.categoryId}</span>}
      </div>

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

      <div className="quiz-form__actions">
        <button type="submit" className="btn" disabled={submitting}>
          {submitting ? 'Spremam…' : editing ? 'Spremi izmjene' : 'Dodaj pitanje'}
        </button>
        {editing && (
          <button type="button" className="btn btn--ghost" onClick={onCancelEdit} disabled={submitting}>
            Odustani
          </button>
        )}
      </div>
    </form>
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
      ?? form.querySelector(errors.answers ? '#answer-0' : 'input[type="radio"]')
    target?.focus()
  })
}
