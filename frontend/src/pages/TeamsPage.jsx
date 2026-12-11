import { useEffect, useId, useState } from 'react'
import { getMyTeams, createTeam, deleteTeam, addTeamMember, removeTeamMember, ApiError } from '../api.js'
import { useAuth } from '../auth.jsx'
import Field from '../components/Field.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'

const formError = (err, fallback) =>
  err instanceof ApiError && err.fieldErrors.form ? err.fieldErrors.form : fallback

// Stranica samo za Sudionika: kreiranje tima i upravljanje članovima timova koje vodi.
export default function TeamsPage() {
  const { user } = useAuth()
  const [teams, setTeams] = useState(null)
  const [loadError, setLoadError] = useState(null)
  const [notice, setNotice] = useState(null)

  // Potvrda opasne radnje: uklanjanje člana ({ team, member }) ili brisanje tima ({ team }).
  const [removeTarget, setRemoveTarget] = useState(null)
  const [removing, setRemoving] = useState(false)
  const [removeError, setRemoveError] = useState(null)

  useEffect(() => {
    getMyTeams().then(setTeams).catch(() => setLoadError('Timovi trenutno nisu dostupni.'))
  }, [])

  const replaceTeam = (updated) => setTeams((list) => list.map((t) => (t.id === updated.id ? updated : t)))

  function onCreated(team) {
    // Odmah prikaži novi tim (i ako se popis još nije učitao), a redoslijed preuzmi od backenda.
    setTeams((list) => [...(list ?? []), team])
    getMyTeams().then((list) => { setTeams(list); setLoadError(null) }).catch(() => {})
    setNotice(`Tim „${team.name}“ je kreiran. Ti si njegov voditelj.`)
  }

  function onAdded(team, login) {
    replaceTeam(team)
    setNotice(`Korisnik ${login} je dodan u tim „${team.name}“.`)
  }

  function openRemove(team, member) {
    setNotice(null)
    setRemoveError(null)
    setRemoveTarget({ team, member })
  }

  async function confirmRemove() {
    setRemoving(true)
    setRemoveError(null)
    try {
      const { team, member } = removeTarget
      if (member) {
        replaceTeam(await removeTeamMember(team.id, member.id))
        setNotice(`${member.name} je uklonjen iz tima „${team.name}“.`)
      } else {
        await deleteTeam(team.id)
        setTeams((list) => list.filter((t) => t.id !== team.id))
        setNotice(`Tim „${team.name}“ je obrisan.`)
      }
      setRemoveTarget(null)
    } catch (err) {
      setRemoveError(formError(err, 'Radnja trenutno nije moguća. Pokušaj ponovno.'))
    } finally {
      setRemoving(false)
    }
  }

  return (
    <section className="teams">
      <h1>Moji timovi</h1>
      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>

      <CreateTeamForm onCreated={onCreated} onStart={() => setNotice(null)} />

      {loadError && <p className="panel__error">{loadError}</p>}
      {teams && teams.length === 0 && (
        <p className="panel__note">Još nisi član nijednog tima. Kreiraj prvi tim iznad.</p>
      )}
      {teams && teams.length > 0 && (
        <ul className="team-list">
          {teams.map((t) => (
            <TeamCard key={t.id} team={t} isLeader={t.leaderId === user.id}
                      onAdded={onAdded} onRemove={openRemove} onStart={() => setNotice(null)} />
          ))}
        </ul>
      )}

      {removeTarget && (
        <RemovalDialog target={removeTarget} busy={removing} error={removeError}
                       onConfirm={confirmRemove} onCancel={() => setRemoveTarget(null)} />
      )}
    </section>
  )
}

/** Potvrda za uklanjanje člana ({ team, member }) ili brisanje cijelog tima ({ team }). */
function RemovalDialog({ target: { team, member }, ...dialogProps }) {
  if (member) {
    return (
      <ConfirmDialog title="Ukloniti člana?" confirmLabel="Da, ukloni" cancelLabel="Ne"
                     busyLabel="Uklanjam…" delaySeconds={2} {...dialogProps}>
        <p>Ukloniti <strong>{member.name}</strong> iz tima <strong>{team.name}</strong>?</p>
      </ConfirmDialog>
    )
  }
  return (
    <ConfirmDialog title="Obrisati tim?" confirmLabel="Da, obriši tim" cancelLabel="Ne, zadrži"
                   busyLabel="Brišem…" {...dialogProps}>
      <p>Jesi li siguran da želiš obrisati tim <strong>{team.name}</strong>?</p>
      <p>Tim i popis njegovih članova bit će trajno obrisani. Ovu radnju ne možeš poništiti.</p>
    </ConfirmDialog>
  )
}

function CreateTeamForm({ onCreated, onStart }) {
  const [name, setName] = useState('')
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    onStart()
    if (!name.trim()) {
      setError('Naziv tima je obavezan')
      return
    }
    setSubmitting(true)
    try {
      onCreated(await createTeam(name))
      setName('')
      setError(null)
    } catch (err) {
      setError(err instanceof ApiError
        ? err.fieldErrors.name ?? err.fieldErrors.form ?? 'Tim nije spremljen.'
        : 'Tim trenutno nije moguće spremiti. Pokušaj ponovno.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="profile__card" onSubmit={onSubmit} noValidate aria-labelledby="new-team">
      <h2 id="new-team">Novi tim</h2>
      <div className="team-inline">
        <Field name="team-name" label="Naziv tima" maxLength={100} required autoComplete="off"
               value={name} error={error}
               onChange={(e) => { setName(e.target.value); setError(null) }} />
        <button type="submit" className="btn" disabled={submitting}>
          {submitting ? 'Spremam…' : 'Kreiraj tim'}
        </button>
      </div>
    </form>
  )
}

function TeamCard({ team, isLeader, onAdded, onRemove, onStart }) {
  return (
    <li className="team-card">
      <div className="quiz-card__top">
        <h2 className="team-card__name">{team.name}</h2>
        {isLeader && <span className="badge badge--open">Voditelj</span>}
      </div>
      <ul className="team-card__members" aria-label={`Članovi tima ${team.name}`}>
        {team.members.map((m) => (
          <li key={m.id}>
            <span>
              <strong>{m.name}</strong> <span className="team-card__username">@{m.username}</span>
              {m.id === team.leaderId && <span className="topbar__role"> voditelj</span>}
            </span>
            {isLeader && m.id !== team.leaderId && (
              <button type="button" className="btn btn--small btn--outline-danger"
                      onClick={() => onRemove(team, m)} aria-label={`Ukloni ${m.name} iz tima`}>
                Ukloni
              </button>
            )}
          </li>
        ))}
      </ul>
      {isLeader && <AddMemberForm team={team} onAdded={onAdded} onStart={onStart} />}
      {isLeader && (
        <div className="quiz-card__actions">
          <button type="button" className="btn btn--small btn--outline-danger" onClick={() => onRemove(team)}>
            Obriši tim
          </button>
        </div>
      )}
    </li>
  )
}

function AddMemberForm({ team, onAdded, onStart }) {
  const id = useId()
  const [login, setLogin] = useState('')
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    onStart()
    const value = login.trim()
    if (!value) {
      setError('Upiši korisničko ime ili e-mail')
      return
    }
    setSubmitting(true)
    try {
      onAdded(await addTeamMember(team.id, value), value)
      setLogin('')
      setError(null)
    } catch (err) {
      setError(err instanceof ApiError
        ? err.fieldErrors.login ?? err.fieldErrors.form ?? 'Član nije dodan.'
        : 'Člana trenutno nije moguće dodati. Pokušaj ponovno.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="team-inline" onSubmit={onSubmit} noValidate>
      <Field name={`member-${id}`} label="Dodaj člana" hint="Korisničko ime ili e-mail registriranog sudionika (ne organizatora ni administratora)."
             autoComplete="off" autoCapitalize="none" spellCheck={false}
             value={login} error={error}
             onChange={(e) => { setLogin(e.target.value); setError(null) }} />
      <button type="submit" className="btn btn--small" disabled={submitting}>
        {submitting ? 'Dodajem…' : 'Dodaj'}
      </button>
    </form>
  )
}
