import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api, setSessionExpiredHandler, tokenStore } from '../api/client'
import type { Me, TokenResponse } from '../api/types'

interface AuthState {
  user: Me | null
  loading: boolean
  signIn: (tokens: TokenResponse) => void
  signOut: () => Promise<void>
  refreshUser: () => Promise<void>
  can: (...permissions: string[]) => boolean
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Me | null>(null)
  const [loading, setLoading] = useState(true)
  const queryClient = useQueryClient()

  const clear = useCallback(() => {
    tokenStore.clear()
    setUser(null)
    queryClient.clear()
  }, [queryClient])

  const refreshUser = useCallback(async () => {
    if (!tokenStore.access && !tokenStore.refresh) {
      setUser(null)
      return
    }
    try {
      setUser(await api.get<Me>('/auth/me'))
    } catch {
      clear()
    }
  }, [clear])

  useEffect(() => {
    setSessionExpiredHandler(clear)
    refreshUser().finally(() => setLoading(false))
  }, [refreshUser, clear])

  const signIn = useCallback((tokens: TokenResponse) => {
    tokenStore.set(tokens.accessToken, tokens.refreshToken)
    setUser(tokens.user)
  }, [])

  const signOut = useCallback(async () => {
    const refreshToken = tokenStore.refresh
    if (refreshToken) {
      await api.post('/auth/logout', { refreshToken }).catch(() => undefined)
    }
    clear()
  }, [clear])

  const can = useCallback(
    (...permissions: string[]) => !!user && permissions.some((p) => user.permissions.includes(p)),
    [user],
  )

  const value = useMemo(
    () => ({ user, loading, signIn, signOut, refreshUser, can }),
    [user, loading, signIn, signOut, refreshUser, can],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}

/** Renders children only when the user holds at least one of the permissions. UI convenience only: the API enforces permissions. */
export function Can({ perm, children }: { perm: string | string[]; children: ReactNode }) {
  const { can } = useAuth()
  const list = Array.isArray(perm) ? perm : [perm]
  return can(...list) ? <>{children}</> : null
}
