import { useEffect, useState } from 'react'
import { useAuth, roleLabel } from '../auth.jsx'
import { updateProfile, changePassword } from '../api.js'
import Field from '../components/Field.jsx'
import OrganizerRequestCard from '../components/OrganizerRequestCard.jsx'

/** Npr. "Ana Horvat" → "AH". */
const initials = (name) => name.split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('')

export default function UserPage() {
  const { user, loading, setUser } = useAuth()

  const [profile, setProfile] = useState({
    name: '',
    username: '',
    email: '',
  })

  const [password, setPassword] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  })

  const [profileMessage, setProfileMessage] = useState('')
  const [passwordMessage, setPasswordMessage] = useState('')
  const [profileError, setProfileError] = useState('')
  const [passwordError, setPasswordError] = useState('')

  useEffect(() => {
    if (user) {
      setProfile({
        name: user.name,
        username: user.username,
        email: user.email,
      })
    }
  }, [user])

  const handleProfileChange = (e) => {
    setProfile({
      ...profile,
      [e.target.name]: e.target.value,
    })
  }

  const handlePasswordChange = (e) => {
    setPassword({
      ...password,
      [e.target.name]: e.target.value,
    })
  }

  const saveProfile = async (e) => {
    e.preventDefault()

    setProfileMessage('')
    setProfileError('')

    try {
      const updatedUser = await updateProfile(profile)
      setUser(updatedUser)
      
      setProfileMessage('Podaci su uspješno spremljeni.')
    } catch (error) {
      setProfileError(
        error.fieldErrors?.form ||
        Object.values(error.fieldErrors || {})[0] ||
        'Greška prilikom spremanja podataka.'
      )
    }
  }

  const savePassword = async (e) => {
    e.preventDefault()

    setPasswordMessage('')
    setPasswordError('')

    if (password.newPassword !== password.confirmPassword) {
      setPasswordError('Nove lozinke se ne podudaraju.')
      return
    }

    try {
      await changePassword({
        currentPassword: password.currentPassword,
        newPassword: password.newPassword,
      })

      setPassword({
        currentPassword: '',
        newPassword: '',
        confirmPassword: '',
      })

      setPasswordMessage('Lozinka je uspješno promijenjena.')
    } catch (error) {
      setPasswordError(
        error.fieldErrors?.form ||
        Object.values(error.fieldErrors || {})[0] ||
        'Greška prilikom promjene lozinke.'
      )
    }
  }

  if (loading) return <p>Učitavanje...</p>
  if (!user) return null

  return (
    <section className="profile">
      <div className="profile__head">
        <span className="profile__avatar" aria-hidden="true">{initials(user.name)}</span>
        <div>
          <h1>Moj profil</h1>
          <p className="profile__sub">{user.email} · <span className="topbar__role">{roleLabel(user.role)}</span></p>
        </div>
      </div>

      <form className="profile__card" onSubmit={saveProfile} aria-labelledby="profile-data">
        <h2 id="profile-data">Osobni podaci</h2>
        <div role="status">{profileMessage && <p className="auth__success">{profileMessage}</p>}</div>
        {profileError && <p className="auth__error" role="alert">{profileError}</p>}

        <Field name="name" label="Ime i prezime" autoComplete="name" required
               value={profile.name} onChange={handleProfileChange} />
        <div className="field-grid">
          <Field name="username" label="Korisničko ime" autoComplete="username" required
                 autoCapitalize="none" spellCheck={false}
                 value={profile.username} onChange={handleProfileChange} />
          <Field name="email" label="E-mail" type="email" autoComplete="email" required
                 value={profile.email} onChange={handleProfileChange} />
        </div>

        <div className="quiz-form__actions">
          <button type="submit" className="btn">Spremi podatke</button>
        </div>
      </form>

      <form className="profile__card" onSubmit={savePassword} aria-labelledby="profile-password">
        <h2 id="profile-password">Promjena lozinke</h2>
        <div role="status">{passwordMessage && <p className="auth__success">{passwordMessage}</p>}</div>
        {passwordError && <p className="auth__error" role="alert">{passwordError}</p>}

        <Field name="currentPassword" label="Trenutačna lozinka" type="password"
               autoComplete="current-password" required
               value={password.currentPassword} onChange={handlePasswordChange} />
        <div className="field-grid">
          <Field name="newPassword" label="Nova lozinka" type="password" autoComplete="new-password"
                 minLength={8} required hint="Najmanje 8 znakova."
                 value={password.newPassword} onChange={handlePasswordChange} />
          <Field name="confirmPassword" label="Potvrdi novu lozinku" type="password" autoComplete="new-password"
                 minLength={8} required
                 value={password.confirmPassword} onChange={handlePasswordChange} />
        </div>

        <div className="quiz-form__actions">
          <button type="submit" className="btn">Promijeni lozinku</button>
        </div>
      </form>

      <OrganizerRequestCard />
    </section>
  )
}