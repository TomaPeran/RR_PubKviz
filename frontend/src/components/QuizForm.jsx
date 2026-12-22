import { useState } from 'react'
import { ApiError } from '../api.js'
import { Link } from '../router.jsx'
import Field from './Field.jsx'

export const EMPTY_QUIZ = { name: '', description: '', date: '', time: '', location: '', maxTeams: '' }

const pad = (n) => String(n).padStart(2, '0')
const localDate = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`

/** Današnji datum u obliku "2026-12-06" za atribut min na polju za datum. */
function today() {
  return localDate(new Date())
}

/** Kviz s backenda → vrijednosti forme; datum i vrijeme u lokalnoj zoni preglednika. */
export function quizToValues(quiz) {
  const d = new Date(quiz.startsAt)
  return {
    name: quiz.name,
    description: quiz.description ?? '',
    date: localDate(d),
    time: `${pad(d.getHours())}:${pad(d.getMinutes())}`,
    location: quiz.location,
    maxTeams: String(quiz.maxTeams),
  }
}

// Iste provjere kao na backendu (CreateQuizRequest.java, QuizService.update), da korisnik grešku vidi odmah.
// registeredTeams: koliko je timova već prijavljeno (samo kod uređivanja; maksimum ne smije biti manji).
export function validate(v, registeredTeams = 0) {
  const e = {}
  if (!v.name.trim()) e.name = 'Naziv je obavezan'
  if (!v.date) e.date = 'Datum je obavezan'
  if (!v.time) e.time = 'Vrijeme je obavezno'
  if (v.date && v.time && new Date(`${v.date}T${v.time}`) <= new Date()) {
    e.date = 'Datum i vrijeme ne mogu biti u prošlosti'
  }
  if (!v.location.trim()) e.location = 'Lokacija je obavezna'
  const max = Number(v.maxTeams)
  if (v.maxTeams === '') e.maxTeams = 'Maksimalan broj timova je obavezan'
  else if (!Number.isInteger(max) || max < 1) e.maxTeams = 'Maksimalan broj timova mora biti cijeli broj barem 1'
  else if (max > 500) e.maxTeams = 'Maksimalan broj timova može biti najviše 500'
  else if (max < registeredTeams)
    e.maxTeams = `Već je prijavljeno timova: ${registeredTeams}. Maksimalan broj timova ne može biti manji od toga.`
  return e
}

/**
 * Forma za podatke kviza (kreiranje i uređivanje). `onSubmit` dobiva podatke u obliku koji očekuje
 * backend i vraća Promise; greške s backenda prikazuju se uz polja.
 */
export default function QuizForm({ initial, submitLabel, onSubmit, registeredTeams = 0 }) {
  const [values, setValues] = useState(initial)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  function onChange(e) {
    const { name, value } = e.target
    setValues((v) => ({ ...v, [name]: value }))
    if (errors[name]) setErrors((er) => ({ ...er, [name]: undefined }))
  }

  async function submit(e) {
    e.preventDefault()
    setFormError(null)
    const found = validate(values, registeredTeams)
    setErrors(found)
    if (Object.keys(found).length) return

    setSubmitting(true)
    try {
      await onSubmit({
        name: values.name,
        description: values.description,
        // Datum i vrijeme u lokalnoj zoni preglednika → jedan trenutak (UTC) za backend.
        startsAt: new Date(`${values.date}T${values.time}`).toISOString(),
        location: values.location,
        maxTeams: Number(values.maxTeams),
      })
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.fieldErrors).length) {
        const { startsAt, form, ...rest } = err.fieldErrors
        setErrors(startsAt ? { ...rest, date: startsAt } : rest)
        if (form) setFormError(form)
      } else {
        setFormError('Kviz trenutno nije moguće spremiti. Pokušaj ponovno.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="quiz-form" onSubmit={submit} noValidate>
      {formError && <p className="auth__error" role="alert">{formError}</p>}

      <FormSection num={1} title="Osnovno" text="Naziv i opis vide timovi na popisu kvizova.">
        <Field name="name" label="Naziv" placeholder="Božićni pub kviz" maxLength={200}
               value={values.name} onChange={onChange} error={errors.name} />

        <div className="field">
          <label className="field__label" htmlFor="description">Opis <span className="field__optional">(nije obavezno)</span></label>
          <div className="field__control">
            <textarea id="description" name="description" rows={3} maxLength={2000}
                      placeholder="Teme, pravila, nagrade…" value={values.description} onChange={onChange} />
          </div>
        </div>
      </FormSection>

      <FormSection num={2} title="Kada i gdje" text="Kviz se može pokrenuti najkasnije 30 minuta nakon zakazanog početka.">
        <div className="field-grid">
          <Field name="date" label="Datum" type="date" min={today()}
                 value={values.date} onChange={onChange} error={errors.date} />
          <Field name="time" label="Vrijeme" type="time"
                 value={values.time} onChange={onChange} error={errors.time} />
        </div>

        <Field name="location" label="Lokacija" placeholder="Pub Cedar & Anchor, Ilica 12" maxLength={255}
               value={values.location} onChange={onChange} error={errors.location} />
      </FormSection>

      <FormSection num={3} title="Timovi" text="Koliko se timova najviše može prijaviti na kviz.">
        <Field name="maxTeams" label="Maksimalan broj timova" type="number" min={Math.max(1, registeredTeams)} max={500}
               step={1} placeholder="npr. 12" value={values.maxTeams} onChange={onChange} error={errors.maxTeams}
               hint={registeredTeams > 0 ? `Trenutno prijavljeno timova: ${registeredTeams}` : 'Između 1 i 500.'} />
      </FormSection>

      <div className="quiz-form__actions">
        <Link to="/organizer" className="btn btn--ghost">Odustani</Link>
        <button type="submit" className="btn btn--dark" disabled={submitting}>
          {submitting ? 'Spremam…' : submitLabel}
        </button>
      </div>
    </form>
  )
}

/** Dio forme s rednim brojem, naslovom i kratkim objašnjenjem lijevo te poljima desno. */
function FormSection({ num, title, text, children }) {
  return (
    <section className="form-section" aria-labelledby={`form-section-${num}`}>
      <div className="form-section__head">
        <span className="form-section__num" aria-hidden="true">{num}</span>
        <div>
          <h2 id={`form-section-${num}`}>{title}</h2>
          <p>{text}</p>
        </div>
      </div>
      <div className="form-section__fields">{children}</div>
    </section>
  )
}
