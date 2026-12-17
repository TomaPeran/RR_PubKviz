import { difficultyLabel } from '../quiz.js'

/** Oznaka težine pitanja; ništa za pitanje kojem težina nije određena. */
export default function DifficultyBadge({ value }) {
  const label = difficultyLabel(value)
  if (!label) return null
  return <span className={`badge badge--difficulty badge--${value}`}>{label}</span>
}
