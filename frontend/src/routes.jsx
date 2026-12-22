import { useEffect } from 'react'
import { navigate } from './router.jsx'
import QuizzesPage from './pages/QuizzesPage.jsx'
import QuizDetailsPage from './pages/QuizDetailsPage.jsx'
import QuizPlayPage from './pages/QuizPlayPage.jsx'
import StandingsPage from './pages/StandingsPage.jsx'
import UserPage from './pages/UserPage.jsx'
import OrganizerPage from './pages/OrganizerPage.jsx'
import CreateQuizPage from './pages/CreateQuizPage.jsx'
import QuizQuestionsPage from './pages/QuizQuestionsPage.jsx'
import CategoriesPage from './pages/CategoriesPage.jsx'
import ScoresPage from './pages/ScoresPage.jsx'
import RegisteredTeamsPage from './pages/RegisteredTeamsPage.jsx'
import EditQuizPage from './pages/EditQuizPage.jsx'
import PresentationPage from './pages/PresentationPage.jsx'
import QrPage from './pages/QrPage.jsx'
import AdminPage from './pages/AdminPage.jsx'
import AdminQuizzesPage from './pages/AdminQuizzesPage.jsx'
import TeamsPage from './pages/TeamsPage.jsx'
import ResultsPage from './pages/ResultsPage.jsx'

/*
 * Popis stranica i tko ih smije otvoriti – jedno mjesto za kontrolu pristupa (T-08).
 *
 *   roles izostavljen   → javna stranica (vidi je i neprijavljeni korisnik)
 *   roles: []           → samo prijavljeni korisnik, bilo koja uloga
 *   roles: ['Organizer']→ samo navedene uloge
 *
 * Nova stranica = novi redak ovdje (+ stavka u MENU ako treba biti u izborniku).
 * Uloge su nazivi iz tablice role: 'Administrator', 'Organizer', 'Participant'.
 */
/** Zamjenjuje trenutnu adresu drugom (bez novog zapisa u povijesti preglednika). */
function Redirect({ to }) {
  useEffect(() => navigate(to, { replace: true }), [to])
  return null
}

export const ROUTES = [
  // Početna stranica je popis kvizova.
  { path: '/', element: <QuizzesPage />, roles: [] },
  { path: '/user', element: <UserPage />, roles: [] },
  // Stara adresa popisa kvizova, da spremljene poveznice i dalje rade.
  { path: '/quizzes', element: <Redirect to="/" />, roles: [] },
  { path: '/quizzes/details', element: <QuizDetailsPage />, roles: [] },
  { path: '/quizzes/play', element: <QuizPlayPage />, roles: [] },
  { path: '/quizzes/standings', element: <StandingsPage />, roles: [] },
  { path: '/organizer', element: <OrganizerPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/new', element: <CreateQuizPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/edit', element: <EditQuizPage />, roles: ['Organizer'] },
  // Kviz se bira parametrom ?quiz=<id> jer router ne podržava parametre u putanji.
  { path: '/organizer/quizzes/questions', element: <QuizQuestionsPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/present', element: <PresentationPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/qr', element: <QrPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/scores', element: <ScoresPage />, roles: ['Organizer'] },
  { path: '/organizer/quizzes/teams', element: <RegisteredTeamsPage />, roles: ['Organizer'] },
  { path: '/organizer/categories', element: <CategoriesPage />, roles: ['Organizer'] },
  { path: '/teams', element: <TeamsPage />, roles: ['Participant'] },
  { path: '/results', element: <ResultsPage />, roles: ['Participant'] },
  { path: '/admin', element: <AdminPage />, roles: ['Administrator'] },
  { path: '/admin/quizzes', element: <AdminQuizzesPage />, roles: ['Administrator'] },
]

/** Stavke izbornika; svaka se prikazuje samo korisniku koji smije otvoriti tu stranicu. */
export const MENU = [
  { to: '/', label: 'Kvizovi' },
  { to: '/organizer', label: 'Moji kvizovi' },
  { to: '/teams', label: 'Moji timovi' },
  { to: '/results', label: 'Povijest kvizova' },
  { to: '/admin', label: 'Administracija' },
  { to: '/admin/quizzes', label: 'Svi kvizovi' },
]

export function findRoute(pathname) {
  return ROUTES.find((r) => r.path === pathname)
}

/** Smije li korisnik (ili null za neprijavljenog) otvoriti stranicu s danim pravilom. */
export function canAccess(user, roles) {
  if (roles === undefined) return true
  if (!user) return false
  return roles.length === 0 || roles.includes(user.role)
}

/** Stavke izbornika dostupne ovom korisniku. */
export function menuFor(user) {
  return MENU.filter((item) => canAccess(user, findRoute(item.to)?.roles))
}

/** Dopušta samo lokalne putanje (npr. "/admin"), da ?next= ne može voditi na drugu stranicu na internetu. */
export function safeNext(next) {
  return next && next.startsWith('/') && !next.startsWith('//') && !next.startsWith('/\\') ? next : '/'
}
