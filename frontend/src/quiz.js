// Zajednički pomoćnici za kvizove.

const STATUS_LABELS = {
  open: 'Otvoren za prijave',
  in_progress: 'U tijeku',
  finished: 'Završen',
  cancelled: 'Otkazan',
}

export const quizStatusLabel = (status) => STATUS_LABELS[status] ?? status

/**
 * Smiju li se kviz i njegova pitanja još mijenjati. Isto pravilo kao Quiz.isChangeable na backendu:
 * samo otvoren kviz koji još nije počeo (zakazani posao mu status mijenja tek do minutu nakon početka).
 */
export const isQuizEditable = (quiz) => quiz.status === 'open' && new Date(quiz.startsAt) > new Date()

/** Npr. "7 od 10 mjesta slobodno" (polja freeSpots i maxTeams s backenda). */
export const freeSpotsLabel = (quiz) => `${quiz.freeSpots} od ${quiz.maxTeams} mjesta slobodno`

/** Npr. "čet, 18. 12. 2026. u 20:00" u lokalnom vremenu preglednika. */
export function formatQuizDate(iso) {
  const d = new Date(iso)
  const date = d.toLocaleDateString('hr-HR', { weekday: 'short', day: 'numeric', month: 'numeric', year: 'numeric' })
  const time = d.toLocaleTimeString('hr-HR', { hour: '2-digit', minute: '2-digit' })
  return `${date} u ${time}`
}
