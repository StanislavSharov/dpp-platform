import { apiClient, get } from '../../src/shared/api/apiClient';
import type { AuthResponse, LoginRequest } from './authTypes';

export function login (credentials: LoginRequest): Promise<AuthResponse> {
    return apiClient.post<AuthResponse>("/api/auth/login", credentials)

}