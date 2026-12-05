import { useState } from 'react'
import { login, ApiError } from '../api.js'
import { navigate, Link } from '../router.jsx'
import { useAuth } from '../auth.jsx'
import { safeNext } from '../routes.jsx'
import Brand from '../components/Brand.jsx'
import Icon from '../components/Icon.jsx'
import Field from '../components/Field.jsx'
import AuthLayout from './AuthLayout.jsx'

export default function LoginPage({ search }) {
  const params = new URLSearchParams(search)
  const justRegistered = params.get('registered') === '1'
  // Ako je korisnik poslan na prijavu sa zaštićene stranice, nakon prijave ga vraćamo na nju.
  const next = params.get('next')
  const { setUser } = useAuth()

  const [values, setValues] = useState({ email: '', password: '' })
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

    // Ovdje provjeravamo samo da polja nisu prazna; je li e-mail ili lozinka kriva zna samo backend.
    const found = {}
    if (!values.email.trim()) found.email = 'E-mail je obavezan'
    if (!values.password) found.password = 'Lozinka je obavezna'
    setErrors(found)
    if (Object.keys(found).length) return

    setSubmitting(true)
    try {
      const user = await login(values.email, values.password)
      setUser(user)
      navigate(safeNext(next), { replace: true })
    } catch (err) {
      // 401: "Pogrešan e-mail ili lozinka", 403: račun deaktiviran – poruka dolazi s backenda.
      if (err instanceof ApiError && err.fieldErrors.form) {
        setFormError(err.fieldErrors.form)
        setValues((v) => ({ ...v, password: '' }))
      } else if (err instanceof ApiError && Object.keys(err.fieldErrors).length) {
        setErrors(err.fieldErrors)
      } else {
        setFormError('Prijava trenutno nije moguća. Pokušaj ponovno.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout>
      <form className="auth__form" onSubmit={onSubmit} noValidate>
        <Brand className="brand--mobile" />
        <h2>Prijava</h2>
        <p className="auth__sub">Dobro došao natrag! Prijavi se i nastavi gdje si stao.</p>

        {justRegistered && !formError && (
          <p className="auth__success">Registracija je uspješna! Sada se možeš prijaviti.</p>
        )}
        {next && !justRegistered && !formError && (
          <p className="auth__note">Za tu stranicu se prvo trebaš prijaviti.</p>
        )}
        {formError && (
          <p className="auth__error" role="alert">
            {formError}
          </p>
        )}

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
          type={showPassword ? 'text' : 'password'}
          autoComplete="current-password"
          placeholder="••••••••"
          maxLength={72}
          value={values.password}
          onChange={onChange}
          error={errors.password}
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

        <button type="submit" className="btn" disabled={submitting}>
          <Icon name="logIn" size={16} />
          {submitting ? 'Prijavljujem…' : 'Prijavi se'}
        </button>

        <p className="auth__foot">
          Nemaš račun?{' '}
          <Link to="/register" className="link">
            Registriraj se
          </Link>
        </p>
      </form>
    </AuthLayout>
  )
}
