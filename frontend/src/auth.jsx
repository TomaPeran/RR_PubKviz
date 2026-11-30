import { createContext, useContext, useEffect, useState } from 'react'
import { me } from './api.js'

const AuthContext = createContext(null)

/**
 * Pamti tko je prijavljen. Pri svakom učitavanju stranice pita backend (GET /api/auth/me),
 * pa korisnik ostaje prijavljen i nakon osvježavanja – sesija živi na serveru, a ne u pregledniku.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    me()
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setLoading(false))
  }, [])

  return (
    <AuthContext.Provider value={{ user, setUser, loading }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}

const ROLE_NAMES = { Administrator: 'Administrator', Organizer: 'Organizator', Participant: 'Sudionik' }
export const roleLabel = (role) => ROLE_NAMES[role] ?? role
