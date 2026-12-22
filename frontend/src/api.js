const BASE = '/api'

/** Greška s backenda; `fieldErrors` je npr. { email: 'E-mail je već registriran' }. */
export class ApiError extends Error {
  constructor(status, fieldErrors = {}) {
    super(`HTTP ${status}`)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

async function request(path, options) {
  const res = await fetch(`${BASE}${path}`, {
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })

  if (!res.ok) {
    const body = await res.json().catch(() => ({}))
    throw new ApiError(res.status, body.errors ?? {})
  }

  if (res.status === 204) return null

  return res.json()
}

export const register = (data) =>
  request('/auth/register', { method: 'POST', body: JSON.stringify(data) })

/** Prijava; backend postavlja kolačić sesije koji preglednik dalje šalje sam. */
export const login = (email, password) =>
  request('/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) })

/** Trenutno prijavljeni korisnik; baca ApiError 401 ako nitko nije prijavljen. */
export const me = () =>
  request('/auth/me')

export const logout = () =>
  request('/auth/logout', { method: 'POST' })

export const updateProfile = (data) =>
  request('/users/me', {
    method: 'PUT',
    body: JSON.stringify(data),
  })

export const changePassword = (data) =>
  request('/users/me/password', {
    method: 'PUT',
    body: JSON.stringify(data),
  })

/** Podaci za stranice zaštićene ulogom (backend vraća 401/403 ako uloga ne odgovara). */
export const getOrganizerPanel = () => request('/organizer/panel')
export const getAdminPanel = () => request('/admin/panel')
export const getAllUsers = () => request('/admin/users')
/** Svi kvizovi u sustavu; prazan status znači bez filtra. */
export const getAdminQuizzes = (status) =>
  request(`/admin/quizzes${status ? `?status=${encodeURIComponent(status)}` : ''}`)
export const deactivateUser = (id) => request(`/admin/users/${id}/deactivate`, { method: 'POST' })
export const activateUser = (id) => request(`/admin/users/${id}/activate`, { method: 'POST' })

/** Zahtjevi za ulogu organizatora: sudionik šalje, administrator odlučuje. getMyRoleRequest vraća null ako ga nema. */
export const getMyRoleRequest = () => request('/role-requests/me')
export const sendRoleRequest = () => request('/role-requests', { method: 'POST' })
export const getRoleRequests = () => request('/admin/role-requests')
export const approveRoleRequest = (id) => request(`/admin/role-requests/${id}/approve`, { method: 'POST' })
export const rejectRoleRequest = (id) => request(`/admin/role-requests/${id}/reject`, { method: 'POST' })

/** Kvizovi (samo Organizator). */
export const createQuiz = (data) =>
  request('/quizzes', { method: 'POST', body: JSON.stringify(data) })
export const getMyQuizzes = () => request('/quizzes/mine')
export const getQuiz = (id) => request(`/quizzes/${id}`)
export const updateQuiz = (id, data) =>
  request(`/quizzes/${id}`, { method: 'PUT', body: JSON.stringify(data) })
export const cancelQuiz = (id) => request(`/quizzes/${id}/cancel`, { method: 'POST' })
/** Pokreće kviz (status in_progress, prijave se zatvaraju); odgovor je ažurirani kviz. */
export const startQuiz = (id) => request(`/quizzes/${id}/start`, { method: 'POST' })
/** Završava kviz u tijeku (status finished, bodovi se zaključavaju); odgovor je ažurirani kviz. */
export const finishQuiz = (id) => request(`/quizzes/${id}/finish`, { method: 'POST' })
/** Konačni poredak završenog kviza: { quizId, quizName, places: [{ rank, teamName, total }] }. */
export const getStandings = (quizId) => request(`/quizzes/${quizId}/scores/standings`)

/** Dostupni kvizovi (svaki prijavljeni korisnik): nadolazeći, otvoreni, sa slobodnim mjestima. */
export const getAvailableQuizzes = () => request('/quizzes/available')
export const getAvailableQuiz = (id) => request(`/quizzes/available/${id}`)

/** Timovi (samo Sudionik). Odgovor je tim: { id, name, leaderId, members: [{ id, name, username }] }. */
export const getMyTeams = () => request('/teams/mine')
/** Završeni kvizovi na kojima je sudjelovao korisnikov tim: [{ quizId, quizName, startsAt, location, teamId, teamName }]. */
export const getMyResults = () => request('/teams/results')
export const createTeam = (name) =>
  request('/teams', { method: 'POST', body: JSON.stringify({ name }) })
export const deleteTeam = (teamId) => request(`/teams/${teamId}`, { method: 'DELETE' })
/** login = korisničko ime ili e-mail registriranog sudionika. */
export const addTeamMember = (teamId, login) =>
  request(`/teams/${teamId}/members`, { method: 'POST', body: JSON.stringify({ login }) })
export const removeTeamMember = (teamId, userId) =>
  request(`/teams/${teamId}/members/${userId}`, { method: 'DELETE' })

/** Prijava tima na kviz (samo Sudionik). Timovi koje korisnik vodi: [{ id, name, registered }]. */
export const getMyLedTeams = (quizId) => request(`/quizzes/${quizId}/registrations/my-teams`)
/**
 * Prijavljeni timovi (samo organizator kviza): { quizId, quizName, quizStatus, registered, maxTeams,
 * teams: [{ teamId, teamName, leaderName, memberCount, registeredAt }] }.
 */
export const getRegisteredTeams = (quizId) => request(`/quizzes/${quizId}/registrations`)
/** Odgovor: { teamId, teamName, quiz } – quiz s novim brojem slobodnih mjesta. */
export const registerTeam = (quizId, teamId) =>
  request(`/quizzes/${quizId}/registrations`, { method: 'POST', body: JSON.stringify({ teamId }) })
/** Otkazuje prijavu tima (samo voditelj, prije početka kviza); odgovor je isti kao kod prijave. */
export const cancelRegistration = (quizId, teamId) =>
  request(`/quizzes/${quizId}/registrations/${teamId}`, { method: 'DELETE' })

/**
 * Bodovi (samo organizator kviza): { quizId, quizName, quizStatus, questions: [{ id, position, text }],
 * teams: [{ registrationId, teamName, points: { [questionId]: broj }, total, rank }] } – timovi po nazivu.
 */
export const getScoreSheet = (quizId) => request(`/quizzes/${quizId}/scores`)
/** Sprema bodove tima za pitanje; odgovor je cijela tablica bodova s novim zbrojevima i mjestima (rank). */
export const saveScore = (quizId, registrationId, questionId, points) =>
  request(`/quizzes/${quizId}/scores`, {
    method: 'PUT',
    body: JSON.stringify({ registrationId, questionId, points }),
  })

/** Pitanja kviza: { quiz, questions }. */
export const getQuizQuestions = (quizId) => request(`/quizzes/${quizId}/questions`)
// Pitanja za prikaz tijekom kviza; correctAnswer dolazi samo organizatoru kviza.
export const getQuizPlay = (quizId) => request(`/quizzes/${quizId}/play`)
/** Provjera upisanog odgovora na pitanje s upisom; vraća samo { correct }, nikad točan odgovor. */
export const checkTextAnswer = (quizId, questionId, answer) =>
  request(`/quizzes/${quizId}/play/${questionId}/check`, { method: 'POST', body: JSON.stringify({ answer }) })
/** data = { text, answers: [4 teksta], correctAnswer: 0–3 } */
export const addQuestion = (quizId, data) =>
  request(`/quizzes/${quizId}/questions`, { method: 'POST', body: JSON.stringify(data) })
export const copyQuestion = (quizId, sourceId) =>
  request(`/quizzes/${quizId}/questions/copy/${sourceId}`, { method: 'POST' })
export const updateQuestion = (quizId, questionId, data) =>
  request(`/quizzes/${quizId}/questions/${questionId}`, { method: 'PUT', body: JSON.stringify(data) })
export const deleteQuestion = (quizId, questionId) =>
  request(`/quizzes/${quizId}/questions/${questionId}`, { method: 'DELETE' })

/** Kategorije pitanja (samo Organizator): [{ id, name, questionCount }]. */
export const getCategories = () => request('/categories')
/** Sva pitanja svih kategorija: [{ categoryId, categoryName, questions: [...] }]. */
export const getAllCategoryQuestions = () => request('/categories/questions')
/** Pitanja kategorije iz kvizova prijavljenog organizatora; otherCount = broj pitanja iz tuđih kvizova. */
export const getCategoryQuestions = (id) => request(`/categories/${id}/questions`)
export const createCategory = (name) =>
  request('/categories', { method: 'POST', body: JSON.stringify({ name }) })
export const renameCategory = (id, name) =>
  request(`/categories/${id}`, { method: 'PUT', body: JSON.stringify({ name }) })
export const deleteCategory = (id) => request(`/categories/${id}`, { method: 'DELETE' })

// Igranje s mobitela (QR kod)
/** Organizator: kod za QR kviza (nastaje pri prvom pozivu). */
export const getJoinCode = (quizId) => request(`/quizzes/${quizId}/join-code`, { method: 'POST' })
/** Javno: o kojem je kvizu riječ i može li se pridružiti. */
export const getJoinInfo = (code) => request(`/join/${encodeURIComponent(code)}`)
/** Javno: pridruživanje tima; mobitel nakon toga ostaje prijavljen kao voditelj tima. */
export const joinQuiz = (code, teamName) =>
  request(`/join/${encodeURIComponent(code)}`, { method: 'POST', body: JSON.stringify({ teamName }) })
/** Mobitel: trenutno pitanje i odgovor tima. */
export const getLiveState = (quizId) => request(`/quizzes/${quizId}/live`)
/** Mobitel: odgovor na trenutno pitanje ({ choice } ili { text }). */
export const sendLiveAnswer = (quizId, questionId, answer) =>
  request(`/quizzes/${quizId}/live/answer`, { method: 'POST', body: JSON.stringify({ questionId, ...answer }) })
/** Prezentacija: koje je pitanje na ekranu i je li odgovor otkriven. */
export const presentLive = (quizId, position, revealed) =>
  request(`/quizzes/${quizId}/live/present`, { method: 'PUT', body: JSON.stringify({ position, revealed }) })
/** Prezentacija: koliko je timova odgovorilo na trenutno pitanje. */
export const getLiveStats = (quizId) => request(`/quizzes/${quizId}/live/stats`)
