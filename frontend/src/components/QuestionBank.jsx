import { useEffect, useState } from 'react'
import { getAllCategoryQuestions } from '../api.js'
import { DIFFICULTIES, NO_DIFFICULTY, matchesDifficulty } from '../quiz.js'
import { QuestionRow } from './CategoryQuestions.jsx'

const questionsLabel = (n) => (n % 10 === 1 && n % 100 !== 11 ? `${n} pitanje` : `${n} pitanja`)

/**
 * Sva pitanja svih kategorija kao jedan popis (po kategoriji, pa po tekstu), svako s nazivom kategorije.
 * Dohvaća se pri svakom prikazu dijela stranice, pa odgovara trenutnom stanju.
 */
function useQuestionBank() {
  const [questions, setQuestions] = useState(null)
  const [error, setError] = useState(null)

  const reload = () =>
    getAllCategoryQuestions()
      .then((groups) => {
        setQuestions(groups.flatMap((g) => g.questions.map((q) => ({ ...q, categoryName: g.categoryName }))))
        setError(null)
      })
      .catch(() => setError('Pitanja trenutno nisu dostupna.'))

  useEffect(() => { reload() }, [])
  return { questions, error, reload }
}

function BankList({ questions, targets, onCopied }) {
  return (
    <ul className="category-questions__list">
      {questions.map((q) => <QuestionRow key={q.id} question={q} targets={targets} onCopied={onCopied} />)}
    </ul>
  )
}

function Loading({ error }) {
  return error ? <p className="panel__error">{error}</p> : <p className="panel__note">Učitavam pitanja…</p>
}

const GROUPS = [...DIFFICULTIES, { value: NO_DIFFICULTY, label: 'Nije određena' }]

/** Dio "Po težini": padajući popis za svaku težinu (i za pitanja bez težine), otvoren samo jedan. */
export function DifficultyView({ targets }) {
  const { questions, error, reload } = useQuestionBank()
  if (!questions) return <Loading error={error} />
  if (questions.length === 0) return <p className="panel__note">Još nema nijednog pitanja.</p>

  return (
    <div className="question-bank">
      {GROUPS.map((g) => {
        const group = questions.filter((q) => matchesDifficulty(q, g.value))
        return (
          <details key={g.value} name="difficulty-questions" className="category-questions question-bank__group">
            <summary>{g.label} <span className="category-row__count">{questionsLabel(group.length)}</span></summary>
            <div className="category-questions__body">
              {group.length === 0
                ? <p className="panel__note">Nema pitanja ove težine.</p>
                : <BankList questions={group} targets={targets} onCopied={reload} />}
            </div>
          </details>
        )
      })}
    </div>
  )
}

/** Dio "Sva pitanja": jedan popis svih pitanja s kategorijom i težinom. */
export function AllQuestionsView({ targets }) {
  const { questions, error, reload } = useQuestionBank()
  if (!questions) return <Loading error={error} />
  if (questions.length === 0) return <p className="panel__note">Još nema nijednog pitanja.</p>

  return (
    <div className="question-bank">
      <p className="panel__note">Ukupno {questionsLabel(questions.length)}, po kategoriji i abecedi.</p>
      <BankList questions={questions} targets={targets} onCopied={reload} />
    </div>
  )
}
