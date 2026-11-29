import { useState } from 'react'
import { register, ApiError } from '../api.js'
import { navigate, Link } from '../router.jsx'
import Brand from '../components/Brand.jsx'
import Icon from '../components/Icon.jsx'
import AuthLayout from './AuthLayout.jsx'

const EMPTY = { name: '', username: '', email: '', password: '', confirmPassword: '' }
const EMAIL_RE = /^[^@\s]+@[^@\s]+\.[^@\s]+$/
const USERNAME_RE = /^[A-Za-z0-9._-]+$/

// Iste provjere kao na backendu (RegisterRequest.java), da korisnik grešku vidi odmah.
export function validate(v) {
  const e = {}
  if (!v.name.trim()) e.name = 'Ime je obavezno'

  if (!v.username.trim()) e.username = 'Korisničko ime je obavezno'
  else if (v.username.trim().length < 3) e.username = 'Korisničko ime mora imati 3 do 50 znakova'
  else if (!USERNAME_RE.test(v.username.trim()))
    e.username = 'Korisničko ime smije sadržavati samo slova, brojke, točku, crticu i podvlaku'

  if (!v.email.trim()) e.email = 'E-mail je obavezan'
  else if (!EMAIL_RE.test(v.email.trim())) e.email = 'Neispravan format e-maila'

  if (!v.password) e.password = 'Lozinka je obavezna'
  else if (v.password.length < 8) e.password = 'Lozinka mora imati 8 do 72 znaka'

  if (!v.confirmPassword) e.confirmPassword = 'Potvrda lozinke je obavezna'
  else if (v.password !== v.confirmPassword) e.confirmPassword = 'Lozinke se ne podudaraju'
  return e
}

function Field({ name, label, error, hint, toggle, ...inputProps }) {
  return (
    <div className="field">
      <label className="field__label" htmlFor={name}>
        {label}
      </label>
      <div className={`field__control${toggle ? ' field__control--toggle' : ''}`}>
        <input
          id={name}
          name={name}
          aria-invalid={!!error}
          aria-describedby={error ? `${name}-error` : undefined}
          {...inputProps}
        />
        {toggle}
      </div>
      {error ? (
        <span className="field__error" id={`${name}-error`}>
          {error}
        </span>
      ) : (
        hint && <span className="field__hint">{hint}</span>
      )}
    </div>
  )
}

export default function RegisterPage() {
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [showPassword, setShowPassword] = useState(false)

  function onChange(e) {
    const { name, value } = e.target
    setValues((v) => ({ ...v, [name]: value }))
    if (errors[name]) setErrors((er) => ({ ...er, [name]: undefined }))
  }

  async function onSubmit(e) {
    e.preventDefault()
    setFormError(null)
    const found = validate(values)
    setErrors(found)
    if (Object.keys(found).length) return

    setSubmitting(true)
    try {
      await register(values)
      navigate('/login?registered=1')
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.fieldErrors).length) {
        setErrors(err.fieldErrors)
      } else {
        setFormError('Registracija trenutno nije moguća. Pokušaj ponovno.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  const passwordType = showPassword ? 'text' : 'password'

  return (
    <AuthLayout>
      <form className="auth__form" onSubmit={onSubmit} noValidate>
        <Brand className="brand--mobile" />
        <h2>Kreiraj račun</h2>
        <p className="auth__sub">
          Pridruži se kvizu, osnuj tim i penji se na ljestvici.
        </p>

        {formError && (
          <p className="auth__error" role="alert">
            {formError}
          </p>
        )}

        <div className="field-grid">
          <Field
            name="name"
            label="Ime"
            autoComplete="name"
            placeholder="Ana Anić"
            value={values.name}
            onChange={onChange}
            error={errors.name}
          />
          <Field
            name="username"
            label="Korisničko ime"
            autoComplete="username"
            placeholder="kviz_kraljica"
            value={values.username}
            onChange={onChange}
            error={errors.username}
          />
        </div>

        <Field
          name="email"
          label="E-mail"
          type="email"
          autoComplete="email"
          placeholder="you@example.com"
          value={values.email}
          onChange={onChange}
          error={errors.email}
        />

        <Field
          name="password"
          label="Lozinka"
          type={passwordType}
          autoComplete="new-password"
          placeholder="••••••••"
          maxLength={72}
          value={values.password}
          onChange={onChange}
          error={errors.password}
          hint="Najmanje 8 znakova."
          toggle={
            <button
              type="button"
              className="field__toggle"
              onClick={() => setShowPassword((v) => !v)}
              aria-label={showPassword ? 'Sakrij lozinku' : 'Prikaži lozinku'}
            >
              <Icon name={showPassword ? 'eyeOff' : 'eye'} size={16} />
            </button>
          }
        />

        <Field
          name="confirmPassword"
          label="Potvrda lozinke"
          type={passwordType}
          autoComplete="new-password"
          placeholder="••••••••"
          maxLength={72}
          value={values.confirmPassword}
          onChange={onChange}
          error={errors.confirmPassword}
        />

        <button type="submit" className="btn" disabled={submitting}>
          <Icon name="userPlus" size={16} />
          {submitting ? 'Registriram…' : 'Registriraj se'}
        </button>

        <p className="auth__foot">
          Već imaš račun?{' '}
          <Link to="/login" className="link">
            Prijavi se
          </Link>
        </p>
      </form>
    </AuthLayout>
  )
}
