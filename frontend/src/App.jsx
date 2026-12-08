import { useEffect } from 'react'
import { useLocation, navigate, Link } from './router.jsx'
import { AuthProvider, useAuth, roleLabel } from './auth.jsx'
import { findRoute, canAccess, menuFor, safeNext } from './routes.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import UserPage from './pages/UserPage.jsx'
import StatusPage from './pages/StatusPage.jsx'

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
  const route = findRoute(pathname)
  // Zaštićena stranica, a nitko nije prijavljen → na prijavu, uz povratak na ovu stranicu nakon prijave.
  const mustLogIn = !loading && !user && route?.roles !== undefined

  useEffect(() => {
    if (loading) return
    if (user && onAuthPage) {
      navigate(safeNext(new URLSearchParams(search).get('next')), { replace: true })
    } else if (mustLogIn) {
      navigate(`/login?next=${encodeURIComponent(pathname + search)}`, { replace: true })
    }
  }, [loading, user, onAuthPage, mustLogIn, pathname, search])

  // Dok backend ne odgovori tko je prijavljen, ne prikazujemo ništa (izbjegava "bljesak" krive stranice).
  if (loading || mustLogIn) return null

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (!user && pathname === '/register') return <RegisterPage />
  if (!user && pathname === '/login') return <LoginPage search={search} />
  if (user && pathname === '/user') return <UserPage />

  let page
  if (!route) page = <StatusPage code={404} />
  else if (!canAccess(user, route.roles)) page = <StatusPage code={403} />
  else page = route.element

  return (
    <div className="page">
      <nav className="nav">
        
        {menuFor(user).map((item) => (
          <Link key={item.to} to={item.to} className={item.to === pathname ? 'active' : undefined}>
            {item.label}
          </Link>
        ))}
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
      <main>{page}</main>
    </div>
  )
}
