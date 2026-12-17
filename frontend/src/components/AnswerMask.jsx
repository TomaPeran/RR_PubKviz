/**
 * Maska točnog odgovora kao kod TextAnswers.mask na backendu: svako slovo i znamenka postaje "_",
 * razmaci i ostali znakovi ostaju. Služi za pregled u formi; tijekom kviza masku šalje backend.
 */
export function maskAnswer(answer) {
  return answer.trim().replace(/\s+/g, ' ').replace(/[\p{L}\p{N}]/gu, '_')
}

/**
 * Prikaz maske kao niza crtica, po jedna za svako slovo, s razmakom između riječi ("_ _ _ _   _ _ _").
 * Čitač zaslona umjesto crtica čuje broj slova po riječima.
 */
export default function AnswerMask({ mask }) {
  const words = mask.split(' ')
  const letters = words.map((w) => [...w].filter((c) => c === '_').length)
  const label = words.length === 1
    ? `Odgovor ima ${lettersLabel(letters[0])}`
    : `Odgovor ima ${words.length} riječi: ${letters.map(lettersLabel).join(', ')}`
  return (
    <span className="answer-mask" role="img" aria-label={label}>
      {words.map((w, i) => (
        <span key={i} className="answer-mask__word">
          {[...w].map((c, j) => (c === '_'
            ? <span key={j} className="answer-mask__slot" />
            : <span key={j} className="answer-mask__char">{c}</span>))}
        </span>
      ))}
    </span>
  )
}

/** "1 slovo", "21 slovo", "3 slova", "11 slova" – znamenke se broje kao slova. */
function lettersLabel(n) {
  return n % 10 === 1 && n % 100 !== 11 ? `${n} slovo` : `${n} slova`
}
