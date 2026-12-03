import { useEffect } from 'react'
import { useLocation, navigate, Link } from './router.jsx'
import { AuthProvider, useAuth, roleLabel } from './auth.jsx'
import { findRoute, canAccess, menuFor, safeNext } from './routes.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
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
  const { user, loading } = useAuth()
  const onAuthPage = pathname === '/register' || pathname === '/login'
  const route = findRoute(pathname)
  // Zaštićena stranica, a nitko nije prijavljen → na prijavu, uz povratak na ovu stranicu nakon prijave.
  const mustLogIn = !loading && !user && route?.roles !== undefined

  useEffect(() => {
    if (loading) return
    if (user && onAuthPage) {
      navigate(safeNext(new URLSearchParams(search).get('next')), { replace: true })
    } else if (mustLogIn) {
      navigate(`/login?next=${encodeURIComponent(pathname)}`, { replace: true })
    }
  }, [loading, user, onAuthPage, mustLogIn, pathname, search])

  // Dok backend ne odgovori tko je prijavljen, ne prikazujemo ništa (izbjegava "bljesak" krive stranice).
  if (loading || mustLogIn) return null

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (!user && pathname === '/register') return <RegisterPage />
  if (!user && pathname === '/login') return <LoginPage search={search} />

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
      <main>{page}</main>
    </div>
  )
}
