import { useEffect, useState } from 'react'

// Minimalni router bez dodatnih paketa: prati URL i mijenja ga bez ponovnog učitavanja stranice.
// Ako tim kasnije (T-04) uvede react-router, ovu datoteku je dovoljno zamijeniti.

/**
 * Prelazak na drugu stranicu. S `{ replace: true }` trenutna stranica se zamjenjuje u povijesti
 * preglednika (koristi se za preusmjeravanja, da gumb Natrag ne vraća na stranicu koja odmah opet preusmjerava).
 */
export function navigate(to, { replace = false } = {}) {
  if (replace) window.history.replaceState(null, '', to)
  else window.history.pushState(null, '', to)
  window.dispatchEvent(new PopStateEvent('popstate'))
}

export function useLocation() {
  const [location, setLocation] = useState(() => ({ ...window.location }))
  useEffect(() => {
    const onChange = () => setLocation({ ...window.location })
    window.addEventListener('popstate', onChange)
    return () => window.removeEventListener('popstate', onChange)
  }, [])
  return location
}

export function Link({ to, children, ...props }) {
  function onClick(e) {
    if (e.metaKey || e.ctrlKey || e.shiftKey || e.button !== 0) return
    e.preventDefault()
    navigate(to)
  }
  return <a href={to} onClick={onClick} {...props}>{children}</a>
}
