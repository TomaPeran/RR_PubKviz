/** Okrugli znak s inicijalima (npr. "Znalci drugi" → "ZD") uz ime u tablicama i popisima. */
export function initialsOf(name = '') {
  return name.trim().split(/\s+/).slice(0, 2).map((w) => w[0]).join('').toUpperCase() || '?'
}

// Nekoliko toplih boja; ista riječ uvijek dobiva istu boju.
const COLORS = ['#ee7f0a', '#17915a', '#6b4fd8', '#c2410c', '#0e7490', '#342619']

export default function Initials({ name }) {
  const hash = [...name].reduce((h, c) => (h * 31 + c.charCodeAt(0)) >>> 0, 7)
  return (
    <span className="initials" style={{ background: COLORS[hash % COLORS.length] }} aria-hidden="true">
      {initialsOf(name)}
    </span>
  )
}
