import { apiClient } from '../../src/shared/api/apiClient';
import { userResponseSchema } from './authTypes';
import type { LoginRequest } from './authTypes';

export const authApi = {
  register: async (credentials: LoginRequest) => userResponseSchema.parse(await apiClient.post('/api/auth/register', credentials, { auth: false })),
  verifyEmail: (token: string) => apiClient.post<void>('/api/auth/verify-email', { token }, { auth: false }),
  resendVerification: (email: string) => apiClient.post<void>('/api/auth/resend-verification', { email }, { auth: false }),
};
