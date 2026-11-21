import { createContext } from 'react';
import type { LoginRequest } from '../api/authTypes';
import type { AuthState } from './authState';

export type AuthContextValue = AuthState & {
  isAuthenticated: boolean;
  login: (credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  restore: () => Promise<void>;
  dismissRestoreError: () => void;
};
export const AuthContext = createContext<AuthContextValue | undefined>(undefined);
