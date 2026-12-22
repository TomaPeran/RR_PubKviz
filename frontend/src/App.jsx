import { useEffect } from 'react'
import { useLocation, navigate, Link } from './router.jsx'
import { AuthProvider, useAuth, roleLabel } from './auth.jsx'
import { findRoute, canAccess, menuFor, safeNext } from './routes.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import StatusPage from './pages/StatusPage.jsx'
import JoinPage from './pages/JoinPage.jsx'
import LivePage from './pages/LivePage.jsx'
import Brand from './components/Brand.jsx'

export default function App() {
  return (
    <AuthProvider>
      <Routes />
    </AuthProvider>
  )
}

/** Inicijali za okrugli znak korisnika u navigaciji, npr. "Organizer Test" → "OT". */
function initials(name = '') {
  return name.trim().split(/\s+/).slice(0, 2).map((w) => w[0]).join('').toUpperCase() || '?'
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
      // S početne stranice (kvizova) na čisti /login; nakon prijave ionako se vraća na "/".
      const next = pathname === '/' ? '' : `?next=${encodeURIComponent(pathname + search)}`
      navigate(`/login${next}`, { replace: true })
    }
  }, [loading, user, onAuthPage, mustLogIn, pathname, search])

  // Dok backend ne odgovori tko je prijavljen, ne prikazujemo ništa (izbjegava "bljesak" krive stranice).
  if (loading || mustLogIn) return null

  // Mobitel tima (QR kod): cijeli ekran, bez navigacije. Pridruživanje je javno, a /live sam javlja
  // ako mobitel nije pridružen, pa ove putanje nisu u ROUTES (ne preusmjeravaju na prijavu).
  if (pathname === '/join') return <JoinPage search={search} />
  if (pathname === '/live') return <LivePage search={search} />

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (!user && pathname === '/register') return <RegisterPage />
  if (!user && pathname === '/login') return <LoginPage search={search} />

  let page
  if (!route) page = <StatusPage code={404} />
  else if (!canAccess(user, route.roles)) page = <StatusPage code={403} />
  else page = route.element

  return (
    <div className="app">
      <header className="topbar">
        <div className="topbar__inner">
          <Link to="/" className="topbar__brand"><Brand /></Link>
          <nav className="topbar__nav" aria-label="Glavna navigacija">
            {menuFor(user).map((item) => (
              <Link key={item.to} to={item.to} aria-current={item.to === pathname ? 'page' : undefined}>
                {item.label}
              </Link>
            ))}
          </nav>
          <div className="topbar__user">
            {user ? (
              <>
                <Link to="/user" className="topbar__profile" aria-current={pathname === '/user' ? 'page' : undefined}>
                  <span className="topbar__who">
                    <strong>{user.name}</strong>
                    <span className="topbar__role">{roleLabel(user.role)}</span>
                  </span>
                  <span className="topbar__avatar" aria-hidden="true">{initials(user.name)}</span>
                </Link>
                <button type="button" className="topbar__logout" onClick={log_out}>Odjava</button>
              </>
            ) : (
              <>
                <Link to="/login">Prijava</Link>
                <Link to="/register" className="btn btn--small">Registracija</Link>
              </>
            )}
          </div>
        </div>
      </header>
      <main className="page">{page}</main>
    </div>
  )
}
