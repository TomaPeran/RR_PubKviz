// Zajednički pomoćnici za kvizove.

const STATUS_LABELS = {
  open: 'Otvoren za prijave',
  in_progress: 'U tijeku',
  finished: 'Završen',
  cancelled: 'Otkazan',
  closed: 'Zatvoren',
}

/** Koliko nakon zakazanog početka organizator još smije pokrenuti kviz (Quiz.START_GRACE na backendu). */
const START_GRACE_MS = 30 * 60 * 1000

export const quizStatusLabel = (status) => STATUS_LABELS[status] ?? status

/** Težine pitanja redom od najlakše; vrijednosti su iste kao Question.DIFFICULTIES na backendu. */
export const DIFFICULTIES = [
  { value: 'elementary', label: 'Osnovna škola' },
  { value: 'high_school', label: 'Srednja škola' },
  { value: 'university', label: 'Fakultet' },
]

export const difficultyLabel = (value) => DIFFICULTIES.find((d) => d.value === value)?.label

/** Redni broj težine (0 = osnovna škola); pitanje bez težine dobiva -1. */
const difficultyRank = (value) => DIFFICULTIES.findIndex((d) => d.value === value)

/** Vrijednost filtra težine za pitanja kojima težina nije određena. */
export const NO_DIFFICULTY = 'none'

/** Odgovara li pitanje filtru težine ('' = sve težine). */
export const matchesDifficulty = (question, difficulty) =>
  !difficulty || (question.difficulty ?? NO_DIFFICULTY) === difficulty

/** Redoslijed po težini; '' ostavlja zatečeni redoslijed (npr. redni broj ili abecedu). */
export const DIFFICULTY_ORDERS = [
  { value: 'easiest', label: 'Težina: od osnovne škole' },
  { value: 'hardest', label: 'Težina: od fakulteta' },
]

/**
 * Pitanja poredana po težini. Sortiranje je stabilno, pa unutar iste težine ostaje zatečeni redoslijed;
 * pitanja bez težine su uvijek na kraju.
 */
export function sortByDifficulty(questions, order) {
  if (!order) return questions
  const direction = order === 'easiest' ? 1 : -1
  const rank = (q) => difficultyRank(q.difficulty)
  return [...questions].sort((a, b) => (rank(a) < 0) - (rank(b) < 0) || direction * (rank(a) - rank(b)))
}

/**
 * Smiju li se kviz i njegova pitanja još mijenjati. Isto pravilo kao Quiz.isChangeable na backendu:
 * samo otvoren kviz kojem zakazani početak još nije prošao.
 */
export const isQuizEditable = (quiz) => quiz.status === 'open' && new Date(quiz.startsAt) > new Date()

/** Smije li organizator pokrenuti kviz: otvoren je i od zakazanog početka nije prošlo više od 30 minuta. */
export const isQuizStartable = (quiz) =>
  quiz.status === 'open' && Date.now() <= new Date(quiz.startsAt).getTime() + START_GRACE_MS

/** Je li kviz pokrenut (pitanja se tada prikazuju sudionicima). */
export const isQuizStarted = (quiz) => quiz.status === 'in_progress' || quiz.status === 'finished'

/** Npr. "7 od 10 mjesta slobodno" (polja freeSpots i maxTeams s backenda). */
export const freeSpotsLabel = (quiz) => `${quiz.freeSpots} od ${quiz.maxTeams} mjesta slobodno`

/** Npr. "čet, 18. 12. 2026. u 20:00" u lokalnom vremenu preglednika. */
export function formatQuizDate(iso) {
  const d = new Date(iso)
  const date = d.toLocaleDateString('hr-HR', { weekday: 'short', day: 'numeric', month: 'numeric', year: 'numeric' })
  const time = d.toLocaleTimeString('hr-HR', { hour: '2-digit', minute: '2-digit' })
  return `${date} u ${time}`
}
