import type { AuthUser } from '../api/authTypes';

export type AuthStatus = 'loading' | 'authenticated' | 'anonymous' | 'error' | 'signing-out' | 'logout-error';
export type AuthState = {
  accessToken: string | null;
  user: AuthUser | null;
  status: AuthStatus;
  error: unknown;
};
