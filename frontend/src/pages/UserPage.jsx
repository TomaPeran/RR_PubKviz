
import { useEffect, useState } from 'react'
import { useAuth } from '../auth.jsx'
import { navigate, Link } from '../router.jsx'
import { logout, updateProfile, changePassword } from '../api.js'
import '../index.css'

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

  const handleLogout = async () => {
    try {
      await logout()
      setUser(null)
      navigate('/login')
    } catch (error) {
      console.error(error)
    }
  }

  if (loading) return <p>Učitavanje...</p>
  if (!user) return null

  return (
    <div className="page">
      <nav className="nav">
        <Link to="/">Početna</Link>
        <span className="nav__user">
          <a href="/login" onClick={(e) => {
            e.preventDefault()
            handleLogout()
          }}>
            Logout
          </a>
        </span>
      </nav>

      <h1>Uređivanje korisničkog profila</h1>

      <h2>Osobni podaci</h2>


      <form className="auth__form" onSubmit={saveProfile}>
        <label>Ime i prezime </label>
        <input
          name="name"
          value={profile.name}
          onChange={handleProfileChange}
          required
        />
        <br></br>

        <label>Korisničko ime </label>
        <input
          name="username"
          value={profile.username}
          onChange={handleProfileChange}
          required
        />
        <br></br>

        <label>E-mail </label>
        <input
          type="email"
          name="email"
          value={profile.email}
          onChange={handleProfileChange}
          required
        />
        <br></br>

        <button type="submit">Spremi podatke</button>

        {profileMessage && <p>{profileMessage}</p>}
        {profileError && <p className="error">{profileError}</p>}
      </form>

      <hr />

      <h2>Promjena lozinke </h2>

      <form className="auth__form" onSubmit={savePassword}>
        <label>Trenutačna lozinka</label>
        <input
          type="password"
          name="currentPassword"
          value={password.currentPassword}
          onChange={handlePasswordChange}
          required
        />
        <br></br>

        <label>Nova lozinka </label>
        <input
          type="password"
          name="newPassword"
          value={password.newPassword}
          onChange={handlePasswordChange}
          minLength={8}
          required
        />
        <br></br>

        <label>Potvrdi novu lozinku </label>
        <input
          type="password"
          name="confirmPassword"
          value={password.confirmPassword}
          onChange={handlePasswordChange}
          minLength={8}
          required
        />
        <br></br>

        <button type="submit">Promijeni lozinku</button>

        {passwordMessage && <p>{passwordMessage}</p>}
        {passwordError && <p className="error">{passwordError}</p>}
      </form>
    </div>
  )
}