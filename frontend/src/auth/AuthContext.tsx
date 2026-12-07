import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api, basicToken, setAuthToken, setUnauthorizedHandler } from '../api/client';
import type { CurrentUser, Role } from '../api/types';

interface Session {
  token: string;
  user: CurrentUser;
}

interface AuthContextValue {
  user: CurrentUser | null;
  hasRole: (role: Role) => boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const STORAGE_KEY = 'ia.session';
const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * Holds the logged-in user. The Basic credentials are kept in sessionStorage, so a reload keeps
 * you logged in and closing the tab logs you out. See the README for the trade-offs of this choice.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [session, setSession] = useState<Session | null>(() => {
    const stored = sessionStorage.getItem(STORAGE_KEY);
    const parsed: Session | null = stored ? JSON.parse(stored) : null;
    setAuthToken(parsed?.token ?? null);
    return parsed;
  });

  const logout = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY);
    setAuthToken(null);
    setSession(null);
    queryClient.clear(); // never show one user's cached data to the next
  }, [queryClient]);

  useEffect(() => setUnauthorizedHandler(logout), [logout]);

  const login = useCallback(async (username: string, password: string) => {
    const token = basicToken(username, password);
    const user = await api.me(token); // throws ApiError(401) on bad credentials
    const next = { token, user };
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    setAuthToken(token);
    setSession(next);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user: session?.user ?? null,
      hasRole: (role) => session?.user.roles.includes(role) ?? false,
      login,
      logout,
    }),
    [session, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}
