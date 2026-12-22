import { useEffect, useState } from 'react'
import { getAdminPanel, getAllUsers } from '../api.js'
import { roleLabel, useAuth } from '../auth.jsx'
import AccountStatusCell from '../components/AccountStatusCell.jsx'
import RoleRequestsAdmin from '../components/RoleRequestsAdmin.jsx'
import Icon from '../components/Icon.jsx'
import Initials from '../components/Initials.jsx'

const ROLE_ICONS = { Administrator: 'shield', Organizer: 'trophy', Participant: 'users' }

// Stranica samo za Administratora (pristup provjeravaju routes.jsx i backend).
export default function AdminPage() {
  const [panel, setPanel] = useState(null)
  const [error, setError] = useState(null)
  // Odobren zahtjev mijenja ulogu korisnika, pa se brojevi po ulozi i popis korisnika učitaju ponovno.
  const [version, setVersion] = useState(0)

  useEffect(() => {
    getAdminPanel().then(setPanel).catch((e) => setError(e.message))
  }, [version])

  return (
    <section>
      <header className="page-hero">
        <h1>Administracija</h1>
        <p className="page-hero__lead">Korisnici, uloge i zahtjevi za ulogu organizatora.</p>
      </header>
      {error && <p className="panel__error">Podaci nisu dostupni ({error}).</p>}
      {panel && (
        <dl className="role-stats">
          {Object.entries(panel.usersByRole).map(([role, count]) => (
            <div key={role} className="role-stats__item">
              <span className="stat__icon"><Icon name={ROLE_ICONS[role] ?? 'users'} size={20} /></span>
              <dt>{roleLabel(role)}</dt>
              <dd>{count}</dd>
            </div>
          ))}
        </dl>
      )}
      <RoleRequestsAdmin onDecided={() => setVersion((v) => v + 1)} />
      <UserDirectory key={version} />
    </section>
  )
}

function matching(users, query) {
  const q = query.trim().toLocaleLowerCase('hr')
  if (!q) return users
  return users.filter((u) => [u.name, u.email].some((t) => t.toLocaleLowerCase('hr').includes(q)))
}

/** Tablica svih korisnika s pretragom po imenu ili e-mailu. */
function UserDirectory() {
  const { user: me } = useAuth()
  const [users, setUsers] = useState(null)
  const [error, setError] = useState(null)
  const [query, setQuery] = useState('')
  const [notice, setNotice] = useState('')

  function changed(updated, message) {
    setUsers((list) => list.map((u) => (u.id === updated.id ? updated : u)))
    setNotice(message)
  }

  useEffect(() => {
    getAllUsers().then(setUsers).catch((e) => setError(e.message))
  }, [])

  if (error) return <p className="panel__error">Popis korisnika nije dostupan ({error}).</p>
  if (!users) return <p className="panel__note">Učitavam korisnike…</p>

  const shown = matching(users, query)
  return (
    <div className="users">
      <h2 id="users-title">Svi korisnici</h2>
      <search className="users__search">
        <label className="field__label" htmlFor="user-search">Pretraži po imenu ili e-mailu</label>
        <div className="field__control">
          <input id="user-search" type="search" value={query} onChange={(e) => setQuery(e.target.value)}
                 placeholder="npr. Ana ili ana@primjer.hr" autoComplete="off" aria-describedby="user-search-count" />
        </div>
        <span className="field__hint" id="user-search-count" aria-live="polite">
          {query.trim() ? `Pronađeno ${shown.length} od ${users.length}` : `Ukupno ${users.length}`}
        </span>
      </search>

      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>
      {shown.length === 0
        ? <p className="panel__note">Nijedan korisnik ne odgovara pretrazi.</p>
        : <UserTable users={shown} myId={me.id} onChanged={changed} />}
    </div>
  )
}

function UserTable({ users, myId, onChanged }) {
  return (
    <div className="users__wrapper" tabIndex={0} role="region" aria-labelledby="users-title">
      <table className="users__table">
        <thead>
          <tr>
            <th scope="col">Ime</th><th scope="col">E-mail</th><th scope="col">Uloga</th><th scope="col">Status</th>
            <th scope="col">Račun</th>
          </tr>
        </thead>
        <tbody>
          {users.map((u) => (
            <tr key={u.id}>
              <th scope="row"><span className="cell-person"><Initials name={u.name} />{u.name}</span></th>
              <td className="cell-muted">{u.email}</td>
              <td><span className="badge badge--role">{roleLabel(u.role)}</span></td>
              <td>
                <span className={`badge ${u.active ? 'badge--open' : 'badge--cancelled'}`}>
                  {u.active ? 'Aktivan' : 'Neaktivan'}
                </span>
              </td>
              <td><AccountStatusCell user={u} isMe={u.id === myId} onChanged={onChanged} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
