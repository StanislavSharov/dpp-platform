import { apiClient } from '../../src/shared/api/apiClient';
import type { LoginRequest, AuthUser } from './authTypes';

export const authApi = {
  register: (credentials: LoginRequest) => apiClient.post<AuthUser>('/api/auth/register', credentials, { auth: false }),
  verifyEmail: (token: string) => apiClient.post<void>('/api/auth/verify-email', { token }, { auth: false }),
  resendVerification: (email: string) => apiClient.post<void>('/api/auth/resend-verification', { email }, { auth: false }),
};
