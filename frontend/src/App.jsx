import { useLocation, Link } from './router.jsx'
import ItemsPage from './pages/ItemsPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import LoginPage from './pages/LoginPage.jsx'

export default function App() {
  const { pathname, search } = useLocation()

  // Registracija i prijava zauzimaju cijeli ekran (bez navigacije i bez uskog stupca).
  if (pathname === '/register') return <RegisterPage />
  if (pathname === '/login') return <LoginPage search={search} />

  return (
    <div className="page">
      <nav className="nav">
        <Link to="/">Početna</Link>
        <Link to="/register">Registracija</Link>
        <Link to="/login">Prijava</Link>
      </nav>
      <main>
        <ItemsPage />
      </main>
    </div>
  )
}
