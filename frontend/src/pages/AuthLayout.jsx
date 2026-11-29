import Brand from '../components/Brand.jsx'
import Icon from '../components/Icon.jsx'
import './auth.css'

const FEATURES = [
  { icon: 'users', text: 'Form a team or join one in seconds' },
  { icon: 'zap', text: 'Live questions, instant answers' },
  { icon: 'trophy', text: 'Track every win on the leaderboard' },
]

/** Podijeljeni ekran (lijevo promo panel, desno forma) za registraciju i prijavu. */
export default function AuthLayout({ children }) {
  return (
    <div className="auth">
      <aside className="auth__hero">
        <Brand />

        <div className="hero__body">
          <span className="hero__chip">Every Thursday · 8 PM</span>
          <h1 className="hero__title">
            Grab a pint.
            <br />
            <em>Settle the argument.</em>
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

        <figure className="hero__quote">
          <blockquote>
            “We went from also-rans to champions in six weeks. The history tab
            keeps us honest.”
          </blockquote>
          <figcaption>The Know-It-Alls · Cedar &amp; Anchor</figcaption>
        </figure>
      </aside>

      <main className="auth__panel">{children}</main>
    </div>
  )
}
