import type { AuthUser } from '../api/authTypes';

export type AuthState = {
  accessToken: string | null;
  user: AuthUser | null;
};