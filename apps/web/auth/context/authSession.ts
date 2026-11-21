import { ApiError, apiClient } from '../../src/shared/api/apiClient';
import { authResponseSchema } from '../api/authTypes';
import type { AuthResponse, LoginRequest } from '../api/authTypes';
import type { AuthState } from './authState';

// One coordinator per browser tab: React remounts do not rotate the cookie twice.
export class AuthSession {
  private state: AuthState = { accessToken: null, user: null, status: 'loading', error: null };
  private listeners = new Set<() => void>();
  private generation = 0;
  private expiresAt = 0;
  private refreshTask: Promise<string> | null = null;
  private mutationTask: Promise<void> | null = null;
  private retryAt = 0;
  private refreshError: unknown;
  constructor(privateClient: typeof apiClient) {
    this.client = privateClient;
    privateClient.setAuthAdapter({
      token: () => this.token(),
      refresh: token => this.refresh(token),
      revision: () => this.generation,
      expire: () => this.expire(),
    });
  }
  private client: typeof apiClient;
  getSnapshot = () => this.state;
  subscribe = (listener: () => void) => { this.listeners.add(listener); return () => { this.listeners.delete(listener); }; };
  private publish(state: AuthState) {
    this.state = state;
    this.listeners.forEach(listener => listener());
  }
  private accept(response: AuthResponse) {
    // A refresh cookie may have been changed in another tab. Never reuse user caches.
    if (this.state.user && this.state.user.id !== response.user.id) this.generation++;
    this.expiresAt = Date.now() + response.expiresIn * 1000;
    this.retryAt = 0;
    this.publish({ accessToken: response.accessToken, user: response.user, status: 'authenticated', error: null });
  }
  expire = () => {
    this.generation++;
    this.expiresAt = 0;
    this.publish({ accessToken: null, user: null, status: 'anonymous', error: null });
  };
  restore = async () => {
    if (!['loading', 'error'].includes(this.state.status)) return;
    this.publish({ ...this.state, status: 'loading', error: null });
    try { await this.refresh(); } catch (error) {
      if (this.state.status === 'loading') this.publish({ ...this.state, status: 'error', error });
    }
  };
  dismissRestoreError = () => {
    // An explicit choice to sign in must not bypass pending work or failed logout.
    if (this.state.status === 'error') this.expire();
  };
  private async token() {
    if (this.state.status !== 'authenticated') throw new ApiError(401, 'SESSION_EXPIRED', 'Please sign in again.');
    if (Date.now() < this.expiresAt - 30000 && this.state.accessToken) return this.state.accessToken;
    return this.refresh();
  }
  private refresh(rejectedToken?: string): Promise<string> {
    if (this.refreshTask) return this.refreshTask;
    if (this.mutationTask || ['anonymous', 'signing-out', 'logout-error'].includes(this.state.status)) {
      return Promise.reject(new ApiError(401, 'SESSION_EXPIRED', 'Please sign in again.'));
    }
    if (rejectedToken && this.state.accessToken && rejectedToken !== this.state.accessToken) return Promise.resolve(this.state.accessToken);
    if (Date.now() < this.retryAt) return Promise.reject(this.refreshError);
    const generation = this.generation;
    this.refreshTask = this.client.post('/api/auth/refresh', undefined, { auth: false })
      .then(raw => {
        const response = authResponseSchema.parse(raw);
        if (generation !== this.generation) throw new DOMException('Session changed', 'AbortError');
        this.accept(response);
        return response.accessToken;
      })
      .catch(error => {
        if (generation === this.generation) {
          if (error instanceof ApiError && [401, 403].includes(error.status)) this.expire();
          else {
            this.refreshError = error;
            this.retryAt = Date.now() + (error instanceof ApiError && error.retryAfter !== null ? error.retryAfter : 3) * 1000;
            this.publish({ ...this.state, status: this.state.user ? 'authenticated' : 'error', error });
          }
        }
        throw error;
      })
      .finally(() => { this.refreshTask = null; });
    return this.refreshTask;
  }
  login = (credentials: LoginRequest): Promise<void> => {
    if (this.mutationTask) return Promise.reject(new Error('A session operation is already in progress.'));
    if (this.state.status === 'logout-error') return Promise.reject(new Error('Retry signing out before signing in.'));
    const refresh = this.refreshTask;
    this.expire();
    this.mutationTask = (async () => {
      await refresh?.catch(() => undefined);
      const response = authResponseSchema.parse(await this.client.post('/api/auth/login', credentials, { auth: false }));
      this.accept(response);
    })().finally(() => { this.mutationTask = null; });
    return this.mutationTask;
  };
  logout = (): Promise<void> => {
    if (this.mutationTask) return this.mutationTask.then(() => this.logout());
    const refresh = this.refreshTask;
    this.generation++;
    this.publish({ accessToken: null, user: null, status: 'signing-out', error: null });
    this.mutationTask = (async () => {
      // Let rotation settle first, then revoke the newest cookie on the server.
      await refresh?.catch(() => undefined);
      try {
        await this.client.post('/api/auth/logout', undefined, { auth: false });
        this.expire();
      } catch (error) {
        // A 401 confirms the cookie no longer identifies an active server session.
        if (error instanceof ApiError && error.status === 401) { this.expire(); return; }
        this.publish({ accessToken: null, user: null, status: 'logout-error', error });
        throw error;
      }
    })().finally(() => { this.mutationTask = null; });
    return this.mutationTask;
  };
}

export const authSession = new AuthSession(apiClient);
