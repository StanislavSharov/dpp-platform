import { afterEach, describe, expect, it, vi } from 'vitest';
import { createApiClient, ApiError } from '../src/shared/api/apiClient';
import { AuthSession } from '../auth/context/authSession';

const user = { id: 'user-1', email: 'one@example.com', firstName: null, lastName: null };
const auth = (token = 'jwt-1', expiresIn = 900) => ({ accessToken: token, tokenType: 'Bearer', expiresIn, user });
const json = (data: unknown, status = 200, headers = {}) => new Response(JSON.stringify(data), { status, headers });
const credentials = { email: user.email, password: 'long password 123' };
function setup(handler: (path: string, init: RequestInit) => Promise<Response> | Response) {
  const fetchMock = vi.fn((path: string, init: RequestInit) => Promise.resolve(handler(path, init)));
  vi.stubGlobal('fetch', fetchMock);
  const client = createApiClient();
  const session = new AuthSession(client);
  return { client, session, fetchMock };
}
afterEach(() => { vi.unstubAllGlobals(); });

describe('Authentication transport and session lifecycle', () => {
  it('restores the cookie session once even with concurrent startup calls', async () => {
    const { session, fetchMock } = setup(() => json(auth()));
    await Promise.all([session.restore(), session.restore()]);
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[0][1].credentials).toBe('include');
    expect(new Headers(fetchMock.mock.calls[0][1].headers).has('Authorization')).toBe(false);
    expect(session.getSnapshot().user).toEqual(user);
  });
  it('sends JWTs and coalesces concurrent 401 refreshes, including delayed old 401s', async () => {
    let refreshes = 0;
    const { client, session } = setup((path, init) => {
      if (path.endsWith('/login')) return json(auth());
      if (path.endsWith('/refresh')) { refreshes++; return json(auth('jwt-2')); }
      return new Headers(init.headers).get('Authorization') === 'Bearer jwt-2' ? json(['organization']) : json({}, 401);
    });
    await session.login(credentials);
    const results = await Promise.all([client.get('/api/organizations'), client.get('/api/organizations'), client.get('/api/organizations')]);
    expect(results).toEqual([['organization'], ['organization'], ['organization']]);
    expect(refreshes).toBe(1);
  });
  it('refreshes a token approaching expiry before making a protected request', async () => {
    const paths: string[] = [];
    const { client, session } = setup(path => {
      paths.push(path);
      if (path.endsWith('/login')) return json(auth('old', 1));
      if (path.endsWith('/refresh')) return json(auth('new'));
      return json([]);
    });
    await session.login(credentials);
    await client.get('/api/organizations');
    expect(paths).toEqual(['/api/auth/login', '/api/auth/refresh', '/api/organizations']);
  });
  it('expires the session on invalid refresh and never loops on 401', async () => {
    const { client, session, fetchMock } = setup(path => path.endsWith('/login') ? json(auth()) : json({}, 401));
    await session.login(credentials);
    await expect(client.get('/api/organizations')).rejects.toMatchObject({ status: 401 });
    expect(session.getSnapshot().status).toBe('anonymous');
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });
  it('stops after one retry when a fresh JWT is also rejected', async () => {
    const { client, session, fetchMock } = setup(path =>
      path.endsWith('/login') || path.endsWith('/refresh') ? json(auth(path)) : json({}, 401));
    await session.login(credentials);
    await expect(client.get('/api/organizations')).rejects.toMatchObject({ status: 401 });
    expect(session.getSnapshot().status).toBe('anonymous');
    expect(fetchMock).toHaveBeenCalledTimes(4);
  });
  it.each([403, 429])('does not refresh or discard the session for protected %s responses', async status => {
    const { client, session, fetchMock } = setup(path => path.endsWith('/login') ? json(auth()) : json({ code: 'DENIED' }, status, { 'Retry-After': '60' }));
    await session.login(credentials);
    await expect(client.get('/api/organizations')).rejects.toMatchObject({ status, retryAfter: 60 });
    expect(session.getSnapshot().status).toBe('authenticated');
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
  it('preserves recoverable network failures and supports retrying startup', async () => {
    let available = false;
    const { session } = setup(() => {
      if (!available) throw new TypeError('offline');
      return json(auth());
    });
    await session.restore();
    expect(session.getSnapshot().status).toBe('error');
    await session.restore();
    expect(session.getSnapshot().status).toBe('error');
    available = true;
    const now = Date.now();
    vi.spyOn(Date, 'now').mockReturnValue(now + 4000);
    await session.restore();
    expect(session.getSnapshot().status).toBe('authenticated');
  });
  it('honors a refresh rate-limit cooldown across concurrent requests', async () => {
    const { client, session, fetchMock } = setup(path => path.endsWith('/login') ? json(auth('old', 1)) : json({}, 429, { 'Retry-After': '120' }));
    await session.login(credentials);
    await expect(client.get('/api/organizations')).rejects.toMatchObject({ status: 429 });
    await expect(client.get('/api/organizations')).rejects.toMatchObject({ status: 429 });
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(session.getSnapshot().user).toEqual(user);
  });
  it('clears local state immediately and revokes the newest cookie after a pending refresh', async () => {
    let resolveRefresh!: (value: Response) => void;
    const paths: string[] = [];
    const { client, session } = setup(path => {
      paths.push(path);
      if (path.endsWith('/login')) return json(auth());
      if (path.endsWith('/refresh')) return new Promise(resolve => { resolveRefresh = resolve; });
      if (path.endsWith('/logout')) return new Response(null, { status: 204 });
      return json({}, 401);
    });
    await session.login(credentials);
    const request = client.get('/api/organizations');
    const rejection = expect(request).rejects.toMatchObject({ name: 'AbortError' });
    await vi.waitFor(() => expect(resolveRefresh).toBeDefined());
    const logout = session.logout();
    expect(session.getSnapshot().user).toBeNull();
    expect(paths).not.toContain('/api/auth/logout');
    resolveRefresh(json(auth('new')));
    await logout;
    await rejection;
    expect(paths.at(-1)).toBe('/api/auth/logout');
    expect(session.getSnapshot().status).toBe('anonymous');
  });
  it('discards late protected responses after logout', async () => {
    let complete!: (value: Response) => void;
    const { client, session } = setup(path => {
      if (path.endsWith('/login')) return json(auth());
      if (path.endsWith('/logout')) return new Response(null, { status: 204 });
      return new Promise(resolve => { complete = resolve; });
    });
    await session.login(credentials);
    const request = client.get('/api/organizations');
    const rejection = expect(request).rejects.toMatchObject({ name: 'AbortError' });
    await vi.waitFor(() => expect(complete).toBeDefined());
    await session.logout();
    complete(json(['private']));
    await rejection;
  });
  it('keeps a failed server logout visible and allows revocation retry', async () => {
    let fail = true;
    const { session } = setup(path => {
      if (path.endsWith('/login')) return json(auth());
      if (fail) throw new TypeError('offline');
      return new Response(null, { status: 204 });
    });
    await session.login(credentials);
    await expect(session.logout()).rejects.toBeInstanceOf(ApiError);
    expect(session.getSnapshot().status).toBe('logout-error');
    expect(session.getSnapshot().accessToken).toBeNull();
    fail = false;
    await session.logout();
    expect(session.getSnapshot().status).toBe('anonymous');
  });
  it('does not attach JWTs or auto-refresh public login/verification calls', async () => {
    const { client, session, fetchMock } = setup(path => path.endsWith('/login') ? json(auth()) : json({}, 401));
    await session.login(credentials);
    await expect(client.post('/api/auth/verify-email', { token: 'bad' }, { auth: false })).rejects.toMatchObject({ status: 401 });
    expect(new Headers(fetchMock.mock.calls[1][1].headers).has('Authorization')).toBe(false);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
  it('rejects non-local API paths before sending credentials', async () => {
    const { client, fetchMock } = setup(() => json({}));
    await expect(client.get('https://example.com/api/data')).rejects.toThrow('local');
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
