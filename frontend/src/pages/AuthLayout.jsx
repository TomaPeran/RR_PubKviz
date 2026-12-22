import Brand from '../components/Brand.jsx'
import Icon from '../components/Icon.jsx'
import './auth.css'

const FEATURES = [
  { icon: 'users', text: 'Okupi tim ili mu se pridruži u par sekundi' },
  { icon: 'zap', text: 'Pitanja uživo, odgovori s mobitela' },
  { icon: 'trophy', text: 'Prati svaku pobjedu na ljestvici' },
]

/** Podijeljeni ekran (lijevo promo panel, desno forma) za registraciju i prijavu. */
export default function AuthLayout({ children }) {
  return (
    <div className="auth">
      <aside className="auth__hero">
        <Brand />

        <div className="hero__body">
          <span className="hero__chip">Pub kviz · svaki tjedan</span>
          <h1 className="hero__title">
            Naruči piće.
            <br />
            <em>Neka pobijedi znanje.</em>
          </h1>
          <ul className="hero__features">
            {FEATURES.map((f) => (
              <li key={f.icon}>
                <span className="hero__icon">
                  <Icon name={f.icon} size={16} />
                </span>
                {f.text}
              </li>
            ))}
          </ul>
        </div>

      </aside>

      <main className="auth__panel">{children}</main>
    </div>
  )
}
