import { useEffect, useState } from 'react'
import { getOrganizerPanel } from '../api.js'

// Stranica samo za Organizatora. Kreiranje i uređivanje kvizova dolazi u Sprintu 2 (T-11 i dalje).
export default function OrganizerPage() {
  const [panel, setPanel] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    getOrganizerPanel().then(setPanel).catch((e) => setError(e.message))
  }, [])

  return (
    <section>
      <h1>Moji kvizovi</h1>
      {panel && <p>Dobro došao, {panel.organizer}! Ovo je stranica samo za organizatore.</p>}
      {error && <p className="panel__error">Podaci nisu dostupni ({error}).</p>}
      <p className="panel__note">Kreiranje kvizova, pitanja i provedba kviza dolaze u Sprintu 2.</p>
    </section>
  )
}
