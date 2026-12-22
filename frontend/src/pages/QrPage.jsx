import { useEffect, useState } from 'react'
import QRCode from 'qrcode'
import { getJoinCode, startQuiz, ApiError } from '../api.js'
import { Link, navigate, useLocation } from '../router.jsx'

/* global __LAN_ORIGINS__ */
/** Adrese ovog računala u lokalnoj mreži (npr. http://192.168.1.20:5173); puni ih vite.config.js. */
const LAN_ORIGINS = typeof __LAN_ORIGINS__ !== 'undefined' ? __LAN_ORIGINS__ : []
const BASE_KEY = 'qr-base-url'
const isLocal = (origin) => /\/\/(localhost|127\.0\.0\.1|\[::1\])(:|$)/.test(origin)
const isTunnel = (url) => /\.trycloudflare\.com/.test(url ?? '')

/** Ručno upisana adresa iz prošlih posjeta; stara adresa tunela se ne pamti jer se mijenja pri svakom pokretanju. */
function savedBase() {
  try {
    const saved = localStorage.getItem(BASE_KEY)
    return saved && !isTunnel(saved) ? saved : null
  } catch {
    return null
  }
}

/** Adresa tunela ako ga je pokrenuo `npm run dev:tunnel` (vite.config.js), inače null. */
async function fetchTunnelUrl() {
  try {
    const res = await fetch('/__public-url', { cache: 'no-store' })
    return res.ok ? (await res.json()).url ?? null : null
  } catch {
    return null
  }
}

/**
 * Adresa koju mobiteli mogu otvoriti, redom: ono što je organizator upisao na ovoj stranici, tunel
 * (radi s bilo koje mreže), ova stranica ako nije localhost, ranije upisana adresa, adresa računala u mreži.
 */
function chooseBase(typed, tunnel) {
  if (typed) return typed
  if (tunnel) return tunnel
  if (!isLocal(window.location.origin)) return window.location.origin
  return savedBase() ?? LAN_ORIGINS[0] ?? window.location.origin
}

/**
 * QR kod za pridruživanje (za projektor): timovi ga skeniraju mobitelom prije početka kviza.
 * Broj prijavljenih timova osvježava se sam; kad su svi tu, organizator odavde pokreće kviz.
 */
export default function QrPage() {
  const { search } = useLocation()
  const quizId = new URLSearchParams(search).get('quiz')
  const [info, setInfo] = useState(null)
  const [error, setError] = useState(null)
  const [typed, setTyped] = useState('')
  const [tunnel, setTunnel] = useState(null)
  const base = chooseBase(typed, tunnel)
  const [svg, setSvg] = useState('')
  const [starting, setStarting] = useState(false)

  useEffect(() => {
    if (!/^\d+$/.test(quizId ?? '')) { setError('Kviz ne postoji'); return }
    let stopped = false
    let timer
    async function poll() {
      try {
        const [i, t] = await Promise.all([getJoinCode(quizId), fetchTunnelUrl()])
        if (stopped) return
        setInfo(i)
        setTunnel(t)
      } catch (err) {
        if (stopped) return
        if (err instanceof ApiError && err.fieldErrors.form) { setError(err.fieldErrors.form); return }
      }
      timer = setTimeout(poll, 3000)
    }
    poll()
    return () => { stopped = true; clearTimeout(timer) }
  }, [quizId])

  const joinUrl = info ? `${base.replace(/\/+$/, '')}/join?code=${info.code}` : ''

  useEffect(() => {
    if (!joinUrl) return
    QRCode.toString(joinUrl, { type: 'svg', margin: 1, errorCorrectionLevel: 'M' })
      .then(setSvg).catch(() => setSvg(''))
  }, [joinUrl])

  function changeBase(value) {
    setTyped(value)
    try { if (!isTunnel(value)) localStorage.setItem(BASE_KEY, value) } catch { /* privatni prozor */ }
  }

  async function onStart() {
    if (!window.confirm(`Pokrenuti kviz „${info.quizName}“? Nakon toga se novi timovi više ne mogu pridružiti.`)) return
    setStarting(true)
    try {
      await startQuiz(quizId)
      navigate(`/organizer/quizzes/present?quiz=${quizId}`)
    } catch (err) {
      setError(err instanceof ApiError && err.fieldErrors.form ? err.fieldErrors.form : 'Kviz se nije mogao pokrenuti.')
      setStarting(false)
    }
  }

  if (error) {
    return (
      <section>
        <h1>QR kod</h1>
        <p className="panel__error">{error}</p>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </section>
    )
  }
  if (!info) return <p className="panel__note">Učitavam…</p>

  return (
    <div className="present qr" role="dialog" aria-modal="true" aria-label={`QR kod: ${info.quizName}`}>
      <header className="present__bar">
        <strong className="present__quiz">{info.quizName}</strong>
        <span className="present__tools">
          <button type="button" className="present__tool" onClick={() => navigate('/organizer')}>Izađi</button>
        </span>
      </header>
      <main className="qr__stage">
        <div className="qr__code" dangerouslySetInnerHTML={{ __html: svg }} role="img"
             aria-label={`QR kod za adresu ${joinUrl}`} />
        <div className="qr__side">
          <p className="present__category">Skeniraj i pridruži se</p>
          <p className="qr__step">1. Skeniraj QR kod kamerom mobitela</p>
          <p className="qr__step">2. Upiši naziv tima</p>
          <p className="qr__step">3. Odgovaraj na pitanja s mobitela</p>
          <p className="qr__count" aria-live="polite">
            Prijavljeno timova: <strong>{info.registeredTeams}</strong> / {info.maxTeams}
          </p>
          {info.joinable ? (
            <button type="button" className="btn present__btn" onClick={onStart} disabled={starting}>
              {starting ? 'Pokrećem…' : 'Pokreni kviz →'}
            </button>
          ) : (
            <p className="present__hint">
              {info.status === 'in_progress'
                ? 'Kviz je već pokrenut, novi timovi se više ne mogu pridružiti.'
                : 'Kviz se više ne može pokrenuti, pa ni pridruživanje nije moguće.'}
            </p>
          )}
        </div>
      </main>
      <details className="qr__settings">
        <summary>Adresa za mobitele</summary>
        <p>
          {isTunnel(base)
            ? 'Koristi se tunel: mobiteli se mogu spojiti s bilo koje mreže, i s mobilnim podacima.'
            : 'Mobiteli moraju biti na istoj Wi-Fi mreži kao ovo računalo. Za bilo koju mrežu pokreni frontend s „npm run dev:tunnel“.'}
        </p>
        <input list="qr-bases" value={base} onChange={(e) => changeBase(e.target.value)} aria-label="Adresa za mobitele" />
        <datalist id="qr-bases">
          {[tunnel, window.location.origin, ...LAN_ORIGINS].filter(Boolean).map((o) => <option key={o} value={o} />)}
        </datalist>
        {isLocal(base) && <p className="qr__warn">„localhost“ radi samo na ovom računalu. Odaberi adresu računala u mreži.</p>}
      </details>
    </div>
  )
}
