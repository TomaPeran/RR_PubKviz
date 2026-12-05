import { Link } from '../router.jsx'

/** Stranica za "nemaš pristup" (403) i "ne postoji" (404). */
export default function StatusPage({ code }) {
  const forbidden = code === 403
  return (
    <section className="status">
      <p className="status__code">{code}</p>
      <h1>{forbidden ? 'Nemaš pristup ovoj stranici' : 'Stranica ne postoji'}</h1>
      <p className="panel__note">
        {forbidden
          ? 'Ova stranica je dostupna samo korisnicima s drugom ulogom.'
          : 'Provjeri adresu ili se vrati na početnu.'}
      </p>
      <Link to="/">Natrag na početnu</Link>
    </section>
  )
}
