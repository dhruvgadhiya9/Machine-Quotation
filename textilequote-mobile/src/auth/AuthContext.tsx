import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, getSession, normalizeServer, setSession, setSessionExpiredHandler } from '../api/client';
import type { Me, TokenResponse } from '../api/types';
import { clearTokens, loadSession, saveSession } from './session';
import { DEFAULT_SERVER_URL } from '../config';

interface AuthState {
  user: Me | null;
  loading: boolean;
  server: string;
  signIn: (server: string, email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  can: (...permissions: string[]) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);
  const [server, setServer] = useState(DEFAULT_SERVER_URL);

  const expire = useCallback(() => {
    const s = getSession().server;
    setSession({ server: s });
    clearTokens(s).catch(() => undefined);
    setUser(null);
  }, []);

  useEffect(() => {
    setSessionExpiredHandler(expire);
    (async () => {
      const stored = await loadSession();
      if (stored) {
        setServer(stored.server);
        setSession(stored);
        if (stored.refreshToken) {
          try {
            setUser(await api.get<Me>('/auth/me'));
          } catch {
            setUser(null);
          }
        }
      }
      setLoading(false);
    })();
  }, [expire]);

  const signIn = useCallback(async (serverUrl: string, email: string, password: string) => {
    const s = normalizeServer(serverUrl);
    setSession({ server: s });
    const tokens = await api.post<TokenResponse>('/auth/login', { email: email.trim(), password, device: 'Android app' });
    const session = { server: s, accessToken: tokens.accessToken, refreshToken: tokens.refreshToken };
    setSession(session);
    await saveSession(session);
    setServer(s);
    setUser(tokens.user);
  }, []);

  const signOut = useCallback(async () => {
    const { refreshToken, server: s } = getSession();
    if (refreshToken) await api.post('/auth/logout', { refreshToken }).catch(() => undefined);
    setSession({ server: s });
    await clearTokens(s);
    setUser(null);
  }, []);

  const can = useCallback((...permissions: string[]) => !!user && permissions.some((p) => user.permissions.includes(p)), [user]);

  const value = useMemo(() => ({ user, loading, server, signIn, signOut, can }), [user, loading, server, signIn, signOut, can]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth outside AuthProvider');
  return ctx;
}
