import { useEffect, useState } from 'react'
import { getAdminPanel } from '../api.js'
import { roleLabel } from '../auth.jsx'

// Stranica samo za Administratora. Popis korisnika i kvizova dolazi u Sprintu 4 (T-30 i dalje).
export default function AdminPage() {
  const [panel, setPanel] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getAdminPanel().then(setPanel).catch((e) => setError(e.message))
  }, [])

  return (
    <section>
      <h1>Administracija</h1>
      {error && <p className="panel__error">Podaci nisu dostupni ({error}).</p>}
      {panel && (
        <table className="panel__table">
          <thead>
            <tr><th>Uloga</th><th>Broj korisnika</th></tr>
          </thead>
          <tbody>
            {Object.entries(panel.usersByRole).map(([role, count]) => (
              <tr key={role}><td>{roleLabel(role)}</td><td>{count}</td></tr>
            ))}
          </tbody>
        </table>
      )}
      <p className="panel__note">Upravljanje korisnicima i pregled svih kvizova dolaze u Sprintu 4.</p>
    </section>
  )
}
