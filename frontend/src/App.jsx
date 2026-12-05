import { useEffect } from 'react'
import { useLocation, navigate, Link } from './router.jsx'
import { AuthProvider, useAuth, roleLabel } from './auth.jsx'
import ItemsPage from './pages/ItemsPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import UserPage from './pages/UserPage.jsx'

export default function App() {
  return (
    <AuthProvider>
      <Routes />
    </AuthProvider>
  )
}

function Routes() {
  const { pathname, search } = useLocation()
  const { user, loading, logout } = useAuth()
  const onAuthPage = pathname === '/register' || pathname === '/login'
  
  const log_out = async () => {
    try {
      await logout()
      navigate('/login')
    } catch (error) {
      console.error('Greška prilikom odjave:', error)
    }
  }

  // Prijavljeni korisnik nema što raditi na prijavi i registraciji – vodi ga na početnu.
  useEffect(() => {
    if (!loading && user && onAuthPage) navigate('/')
  }, [loading, user, onAuthPage])

  // Dok backend ne odgovori tko je prijavljen, ne prikazujemo ništa (izbjegava "bljesak" forme za prijavu).
  if (loading) return null

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (!user && pathname === '/register') return <RegisterPage />
  if (!user && pathname === '/login') return <LoginPage search={search} />
  if (user && pathname === '/user') return <UserPage />

  return (
    <div className="page">
      <nav className="nav">
        
        {user ? (
          <>Prijavljen kao <Link to="/user"><strong>{user.name}</strong></Link> {"("} {roleLabel(user.role)} {")"}
          <span className="nav__user">
            <a href="/login" onClick={(e) => {
            e.preventDefault()
            log_out()
          }}>Logout </a>
          </span></>
        ) : (
          <span className="nav__user">
            <Link to="/register">Registracija</Link> {" · "}
            <Link to="/login">Prijava</Link>
          </span>
        )}
      </nav>
      <main>
        <ItemsPage />
      </main>
    </div>
  )
}
