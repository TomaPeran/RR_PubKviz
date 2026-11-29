import { Link } from '../router.jsx'
import Brand from '../components/Brand.jsx'
import AuthLayout from './AuthLayout.jsx'

// Privremena stranica: na nju se preusmjerava nakon registracije.
// Sama prijava (forma, provjera lozinke, sesija) je zadatak T-07.
export default function LoginPage({ search }) {
  const justRegistered = new URLSearchParams(search).get('registered') === '1'
  return (
    <AuthLayout>
      <div className="auth__form">
        <Brand className="brand--mobile" />
        <h2>Prijava</h2>
        {justRegistered && (
          <p className="auth__success">Registracija je uspješna! Sada se možeš prijaviti.</p>
        )}
        <p className="auth__note">Prijava će biti dostupna uskoro (T-07).</p>
        <p className="auth__foot">
          Nemaš račun?{' '}
          <Link to="/register" className="link">
            Registriraj se
          </Link>
        </p>
      </div>
    </AuthLayout>
  )
}
