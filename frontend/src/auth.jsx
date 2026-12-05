import { createContext, useContext, useEffect, useState } from 'react'
import { me, logout as apiLogout } from './api.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    me()
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setLoading(false))
  }, [])

  const logout = async () => {
    await apiLogout()
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, setUser, loading, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}

const ROLE_NAMES = {
  Administrator: 'Administrator',
  Organizer: 'Organizator',
  Participant: 'Sudionik'
}

export const roleLabel = (role) => ROLE_NAMES[role] ?? role