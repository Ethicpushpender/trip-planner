import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { Loading } from '../components/ui'
import { api, getToken, setToken, setUnauthorizedHandler, type AiStatus, type UserInfo } from './api'

interface Session { user: UserInfo | null; ai: AiStatus | null; signIn: (token: string, user: UserInfo) => void; signOut: () => void }
const SessionContext = createContext<Session>({ user: null, ai: null, signIn: () => {}, signOut: () => {} })
export const useSession = () => useContext(SessionContext)

/** Holds the signed-in user and the AI mode; restores the session from the stored token on load. */
export function SessionProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserInfo | null>(null)
  const [ai, setAi] = useState<AiStatus | null>(null)
  const [ready, setReady] = useState(false)

  const signOut = useCallback(() => { setToken(null); setUser(null); setAi(null) }, [])
  const signIn = useCallback((token: string, u: UserInfo) => { setToken(token); setUser(u) }, [])

  useEffect(() => {
    setUnauthorizedHandler(signOut)
    if (!getToken()) { setReady(true); return }
    api.get<UserInfo>('/auth/me').then(setUser).catch(() => setToken(null)).finally(() => setReady(true))
  }, [signOut])

  useEffect(() => {
    if (user) api.get<AiStatus>('/ai/status').then(setAi).catch(() => setAi(null))
  }, [user])

  if (!ready) return <Loading />
  return <SessionContext.Provider value={{ user, ai, signIn, signOut }}>{children}</SessionContext.Provider>
}
