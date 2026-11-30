import { useEffect } from 'react'
import { useLocation, navigate, Link } from './router.jsx'
import { AuthProvider, useAuth, roleLabel } from './auth.jsx'
import ItemsPage from './pages/ItemsPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'

export default function App() {
  return (
    <AuthProvider>
      <Routes />
    </AuthProvider>
  )
}

function Routes() {
  const { pathname, search } = useLocation()
  const { user, loading } = useAuth()
  const onAuthPage = pathname === '/register' || pathname === '/login'

  // Prijavljeni korisnik nema što raditi na prijavi i registraciji – vodi ga na početnu.
  useEffect(() => {
    if (!loading && user && onAuthPage) navigate('/')
  }, [loading, user, onAuthPage])

  // Dok backend ne odgovori tko je prijavljen, ne prikazujemo ništa (izbjegava "bljesak" forme za prijavu).
  if (loading) return null

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (!user && pathname === '/register') return <RegisterPage />
  if (!user && pathname === '/login') return <LoginPage search={search} />

  return (
    <div className="page">
      <nav className="nav">
        <Link to="/">Početna</Link>
        {user ? (
          <span className="nav__user">
            Prijavljen kao <strong>{user.name}</strong> · {roleLabel(user.role)}
          </span>
        ) : (
          <>
            <Link to="/register">Registracija</Link>
            <Link to="/login">Prijava</Link>
          </>
        )}
      </nav>
      <main>
        <ItemsPage />
      </main>
    </div>
  )
}
