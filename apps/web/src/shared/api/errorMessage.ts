import { ApiError } from './apiClient';

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.code === 'EMAIL_NOT_VERIFIED') return 'Confirm your email before signing in. You can request a new verification email below.';
    if (error.status === 401) return 'Your session expired or the credentials are incorrect. Please sign in again.';
    if (error.status === 403) return 'You do not have permission to perform this action.';
    if (error.status === 429) return error.retryAfter === null ? 'Too many requests. Wait a moment before trying again.' : `Too many requests. Try again after ${error.retryAfter} seconds.`;
    if (error.status >= 500) return 'The server is temporarily unavailable. Please try again.';
    return error.message;
  }
  return 'Something went wrong. Please try again.';
}
