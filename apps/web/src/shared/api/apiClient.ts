export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly retryAfter: number | null;
  readonly retryAt: number;
  constructor(status: number, code: string, message: string, retryAfter: number | null = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.retryAfter = retryAfter;
    this.retryAt = Date.now() + (retryAfter ?? 30) * 1000;
  }
}

export type RequestOptions = Omit<RequestInit, 'method' | 'body'> & {
  auth?: boolean;
};
export type ApiOptions = RequestOptions & { parseResponse?: (text: string) => unknown; serializeBody?: (value: unknown) => string; responseType?: 'json' | 'blob' };
export type AuthAdapter = {
  token: () => Promise<string>;
  refresh: (rejectedToken: string) => Promise<string>;
  revision: () => number;
  expire: () => void;
};

export function createApiClient() {
  let authAdapter: AuthAdapter | undefined;

  async function request<T>(method: string, path: string, options: ApiOptions = {}, body?: unknown): Promise<T> {
    // Never forward a session credential to a caller-supplied external origin.
    if (!path.startsWith('/api/')) throw new Error('API requests must use a local /api/ path');
    const { auth = true, parseResponse = JSON.parse, serializeBody = JSON.stringify, responseType = 'json', ...init } = options;
    const revision = authAdapter?.revision();
    const assertCurrent = () => {
      init.signal?.throwIfAborted();
      if (auth && revision !== authAdapter?.revision()) throw new DOMException('Session changed', 'AbortError');
    };
    let token = auth && authAdapter ? await authAdapter.token() : null;
    assertCurrent();
    for (let attempt = 0; attempt < 2; attempt++) {
      const headers = new Headers(init.headers);
      headers.set('Accept', responseType === 'blob' ? 'image/png' : 'application/json');
      if (token) headers.set('Authorization', `Bearer ${token}`);
      else headers.delete('Authorization');
      let requestBody: BodyInit | undefined;
      if (body instanceof FormData) {
        requestBody = body;
        headers.delete('Content-Type');
      } else if (body !== undefined) {
        requestBody = serializeBody(body);
        headers.set('Content-Type', 'application/json');
      }
      let response: Response;
      let text: string;
      let blob: Blob | undefined;
      try {
        const timeout = AbortSignal.timeout(20000);
        const signal = init.signal ? AbortSignal.any([init.signal, timeout]) : timeout;
        response = await fetch(path, { ...init, method, headers, body: requestBody, credentials: init.credentials ?? 'include', signal });
        if (response.ok && responseType === 'blob') { blob = await response.blob(); text = ''; }
        else text = await response.text();
      } catch (error) {
        if (init.signal?.aborted) throw error;
        throw new ApiError(0, 'NETWORK_ERROR', 'Cannot reach the server. Check your connection and try again.');
      }
      assertCurrent();
      if (blob) return blob as T;
      if (response.status === 401 && auth && authAdapter && token) {
        if (attempt === 0) {
          token = await authAdapter.refresh(token);
          assertCurrent();
          continue;
        }
        authAdapter.expire();
      }
      let data: unknown;
      try { data = text ? (response.ok ? parseResponse(text) : JSON.parse(text)) : undefined; } catch {
        if (response.ok) throw new ApiError(502, 'INVALID_RESPONSE', 'The server returned an invalid response.');
      }
      if (!response.ok) {
        if (auth && response.status === 403 && path !== '/api/me/access-context')
          window.dispatchEvent(new Event('access-invalidated'));
        const details = data && typeof data === 'object' ? data as Record<string, unknown> : {};
        const retry = response.headers.get('Retry-After');
        const seconds = retry === null ? null : /^\d+$/.test(retry) ? Number(retry) : Math.max(0, Math.ceil((Date.parse(retry) - Date.now()) / 1000));
        throw new ApiError(response.status,
          typeof details.code === 'string' ? details.code : `HTTP_${response.status}`,
          typeof details.message === 'string' ? details.message : `Request failed (${response.status}).`,
          seconds !== null && Number.isFinite(seconds) ? seconds : null);
      }
      return data as T;
    }
    throw new ApiError(401, 'SESSION_EXPIRED', 'Your session has expired. Please sign in again.');
  }

  const get = <T>(path: string, options?: ApiOptions) => request<T>('GET', path, options);
  const post = <T>(path: string, body?: unknown, options?: ApiOptions) => request<T>('POST', path, options, body);
  const put = <T>(path: string, body?: unknown, options?: ApiOptions) => request<T>('PUT', path, options, body);
  const patch = <T>(path: string, body?: unknown, options?: ApiOptions) => request<T>('PATCH', path, options, body);
  const del = <T = void>(path: string, options?: ApiOptions) => request<T>('DELETE', path, options);
  return { get, post, put, patch, update: put, delete: del, setAuthAdapter: (adapter: AuthAdapter) => { authAdapter = adapter; } };
}

export const apiClient = createApiClient();
export const { get, post, put, patch, update, delete: del } = apiClient;
export { del as delete };
