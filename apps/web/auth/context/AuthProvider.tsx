import { useCallback, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { login as loginRequest } from '../api/authApi';
import type { LoginRequest } from '../api/authTypes';
import { AuthContext } from './AuthContext';
import type { AuthContextValue } from './AuthContext';
import type { AuthState } from './authState';

const initialState: AuthState = { accessToken: null, user: null };

export function AuthProvider({ children }: { children: ReactNode }) {
  const [auth, setAuth] = useState<AuthState>(initialState);
  const requestVersion = useRef(0);

  const login = useCallback(async (credentials: LoginRequest) => {
    const version = ++requestVersion.current;
    const response = await loginRequest(credentials);

    // Ignore a login superseded by logout or a newer login attempt.
    if (version === requestVersion.current) {
      setAuth({ accessToken: response.accessToken, user: response.user });
    }
  }, []);

  const logout = useCallback(() => {
    requestVersion.current += 1;
    setAuth(initialState);
  }, []);

  const value = useMemo<AuthContextValue>(() => ({
    ...auth,
    isAuthenticated: Boolean(auth.accessToken && auth.user),
    login,
    logout,
  }), [auth, login, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
