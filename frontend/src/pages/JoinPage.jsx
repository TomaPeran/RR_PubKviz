import { useEffect, useState } from 'react'
import { getJoinInfo, joinQuiz, me, ApiError } from '../api.js'
import { navigate } from '../router.jsx'
import { useAuth } from '../auth.jsx'
import Brand from '../components/Brand.jsx'

/**
 * Stranica na koju vodi QR kod (/join?code=ABC234). Voditelj tima upiše samo naziv tima i odmah je u kvizu,
 * bez registracije i bez instalacije aplikacije. Nakon toga ide na mobilno sučelje za odgovaranje.
 */
export default function JoinPage({ search }) {
  const code = (new URLSearchParams(search).get('code') ?? '').trim().toUpperCase()
  const { setUser } = useAuth()
  const [info, setInfo] = useState(null)
  const [error, setError] = useState(null)
  const [teamName, setTeamName] = useState('')
  const [fieldError, setFieldError] = useState(null)
  const [sending, setSending] = useState(false)

  useEffect(() => {
    if (!code) { setError('U poveznici nema koda kviza. Skeniraj QR kod ponovno.'); return }
    getJoinInfo(code)
      .then(setInfo)
      .catch((err) => setError(err instanceof ApiError && err.fieldErrors.form
        ? err.fieldErrors.form : 'Kviz trenutno nije dostupan. Pokušaj ponovno.'))
  }, [code])

  async function onSubmit(e) {
    e.preventDefault()
    setFieldError(null)
    setSending(true)
    try {
      const joined = await joinQuiz(code, teamName)
      // Tim je već prijavljen; ako dohvat korisnika zakaže, /live ionako radi sa sesijom.
      setUser(await me().catch(() => null))
      navigate(`/live?quiz=${joined.quizId}`, { replace: true })
    } catch (err) {
      const errors = err instanceof ApiError ? err.fieldErrors : {}
      // Kod greške (npr. 403) ili "mreža" pomaže pronaći uzrok kad pridruživanje ne uspije.
      const code = err instanceof ApiError ? err.status : 'mreža'
      setFieldError(errors.teamName ?? errors.form ?? `Pridruživanje nije uspjelo (${code}). Pokušaj ponovno.`)
      setSending(false)
    }
  }

  return (
    <div className="mobile">
      <header className="mobile__bar"><Brand /></header>
      <main className="mobile__body">
        {error ? (
          <p className="mobile__error">{error}</p>
        ) : !info ? (
          <p className="mobile__note">Učitavam…</p>
        ) : info.joinedTeam ? (
          <>
            <h1 className="mobile__title">{info.quizName}</h1>
            <p className="mobile__note">Ovaj mobitel je već u kvizu kao tim <strong>{info.joinedTeam}</strong>.</p>
            <button type="button" className="btn mobile__big"
                    onClick={() => navigate(`/live?quiz=${info.quizId}`, { replace: true })}>
              Nastavi
            </button>
          </>
        ) : !info.joinable ? (
          <>
            <h1 className="mobile__title">{info.quizName}</h1>
            <p className="mobile__error">{info.reason}</p>
          </>
        ) : (
          <>
            <p className="mobile__kicker">Pridruži se kvizu</p>
            <h1 className="mobile__title">{info.quizName}</h1>
            <p className="mobile__note">{info.location} · slobodnih mjesta: {info.freeSpots}</p>
            <form className="mobile__form" onSubmit={onSubmit} noValidate>
              <label htmlFor="team-name">Naziv tima</label>
              <input id="team-name" className="mobile__input" value={teamName} maxLength={100}
                     autoComplete="off" autoFocus placeholder="npr. Kvizaši"
                     onChange={(e) => setTeamName(e.target.value)}
                     aria-invalid={!!fieldError} aria-describedby={fieldError ? 'team-error' : undefined} />
              {fieldError && <p id="team-error" className="mobile__error">{fieldError}</p>}
              <button type="submit" className="btn mobile__big" disabled={sending || !teamName.trim()}>
                {sending ? 'Pridružujem…' : 'Pridruži se'}
              </button>
            </form>
            <p className="mobile__hint">Ti si voditelj tima: s ovog mobitela šalješ odgovore za cijeli tim.</p>
          </>
        )}
      </main>
    </div>
  )
}
