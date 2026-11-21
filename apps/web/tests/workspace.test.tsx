import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../auth/context/AuthProvider';
import { AuthSession } from '../auth/context/authSession';
import { apiClient } from '../src/shared/api/apiClient';
import { AppRoutes } from '../src/app/router/AppRouter';
import { createQueryClient } from '../src/app/providers/queryClient';
import { organizationKeys } from '../src/organizations/organizationApi';
import type { AuthUser } from '../auth/api/authTypes';

const alice: AuthUser = { id: 'alice', email: 'alice@example.com', firstName: 'Alice', lastName: 'Example' };
const bob: AuthUser = { id: 'bob', email: 'bob@example.com', firstName: 'Bob', lastName: null };
const auth = (user = alice) => ({ accessToken: 'jwt-' + user.id, tokenType: 'Bearer', expiresIn: 900, user });
const org = (id: string, name: string) => ({ id, name, slug: id, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' });
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });
let authSession: AuthSession;
function mount(path = '/login', session = authSession) {
  const client = createQueryClient();
  render(<QueryClientProvider client={client}><AuthProvider session={session}><MemoryRouter initialEntries={[path]}><AppRoutes /></MemoryRouter></AuthProvider></QueryClientProvider>);
  return client;
}
beforeEach(() => { authSession = new AuthSession(apiClient); authSession.expire(); });
afterEach(() => { vi.unstubAllGlobals(); });

describe('Account and workspace UI', () => {
  it('restores a protected workspace with a fresh coordinator after page reload, then logs out', async () => {
    const fetchMock = vi.fn(async (path: string) => {
      if (path.endsWith('/login') || path.endsWith('/refresh')) return json(auth());
      if (path.endsWith('/logout')) return new Response(null, { status: 204 });
      return json([org('one', 'Organization One')]);
    });
    vi.stubGlobal('fetch', fetchMock);
    await authSession.login({ email: alice.email, password: 'a strong password 123' });
    mount('/organizations');
    await screen.findByRole('option', { name: 'Organization One' });
    cleanup();
    authSession = new AuthSession(apiClient);
    const client = mount('/organizations');
    await screen.findByRole('option', { name: 'Organization One' });
    expect(fetchMock.mock.calls.filter(([path]) => path.endsWith('/refresh'))).toHaveLength(1);
    expect(authSession.getSnapshot().user).toEqual(alice);
    await userEvent.setup().click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeTruthy();
    expect(client.getQueryCache().getAll()).toHaveLength(0);
  });

  it.each(['/login', '/organizations'])('allows signing in after a temporary restore failure on %s', async path => {
    let available = false;
    const fetchMock = vi.fn(async (url: string) => {
      if (!available) return json({}, 502);
      if (url.endsWith('/login')) return json(auth());
      return json([]);
    });
    vi.stubGlobal('fetch', fetchMock);
    authSession = new AuthSession(apiClient);
    mount(path);
    expect(await screen.findByRole('heading', { name: 'Cannot restore your session' })).toBeTruthy();
    expect(screen.queryByRole('combobox', { name: 'Active organization' })).toBeNull();
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Go to sign in' }));
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeTruthy();
    expect(authSession.getSnapshot().status).toBe('anonymous');
    expect(fetchMock).toHaveBeenCalledTimes(1);
    available = true;
    await user.type(screen.getByLabelText('Email'), alice.email);
    await user.type(screen.getByLabelText('Password'), 'a strong password 123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('heading', { name: path === '/organizations' ? 'Organizations' : 'Console home' })).toBeTruthy();
  });

  it('does not offer a restore-error escape for failed server logout', async () => {
    vi.stubGlobal('fetch', vi.fn(async (path: string) => path.endsWith('/login') ? json(auth()) : json({}, 503)));
    await authSession.login({ email: alice.email, password: 'a strong password 123' });
    await expect(authSession.logout()).rejects.toMatchObject({ status: 503 });
    mount('/organizations');
    expect(await screen.findByRole('heading', { name: 'Sign-out incomplete' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Go to sign in' })).toBeNull();
    act(() => authSession.dismissRestoreError());
    expect(authSession.getSnapshot().status).toBe('logout-error');
  });

  it('redirects an unauthenticated deep link without rendering secure controls', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    mount('/organizations');
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeTruthy();
    expect(screen.queryByRole('combobox', { name: 'Active organization' })).toBeNull();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('registers, resends verification, and confirms the token using real endpoint shapes', async () => {
    const calls: Array<{ path: string; body: unknown }> = [];
    vi.stubGlobal('fetch', vi.fn(async (path: string, init: RequestInit) => {
      calls.push({ path, body: init.body ? JSON.parse(String(init.body)) : undefined });
      expect(init.credentials).toBe('include');
      if (path.endsWith('/register')) return json({ ...alice, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' }, 201);
      return new Response(null, { status: 204 });
    }));
    const user = userEvent.setup();
    mount('/register');
    await user.type(screen.getByLabelText('Email'), alice.email);
    await user.type(screen.getByLabelText('Password'), 'a strong password 123');
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByRole('status')).toBeTruthy();
    expect(calls[0]).toEqual({ path: '/api/auth/register', body: { email: alice.email, password: 'a strong password 123' } });
    await user.click(screen.getByRole('link', { name: 'Resend verification email' }));
    await user.type(screen.getByLabelText('Email'), alice.email);
    await user.click(screen.getByRole('button', { name: 'Resend verification' }));
    expect(await screen.findByText(/If your account needs verification/)).toBeTruthy();
    await user.click(screen.getByRole('link', { name: 'Verify email' }));
    await user.type(screen.getByLabelText('Verification token'), 'email-token');
    await user.click(screen.getByRole('button', { name: 'Confirm email' }));
    expect(await screen.findByText(/Your email is verified/)).toBeTruthy();
    expect(calls).toContainEqual({ path: '/api/auth/resend-verification', body: { email: alice.email } });
    expect(calls).toContainEqual({ path: '/api/auth/verify-email', body: { token: 'email-token' } });
  });

  it('prefills email-link tokens without consuming them on render', async () => {
    const fetchMock = vi.fn(async () => new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);
    mount('/verify-email?token=from-email');
    expect((screen.getByLabelText('Verification token') as HTMLInputElement).value).toBe('from-email');
    expect(fetchMock).not.toHaveBeenCalled();
    await userEvent.setup().click(screen.getByRole('button', { name: 'Confirm email' }));
    expect(await screen.findByText(/Your email is verified/)).toBeTruthy();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('shows invalid/expired verification errors and offers resend', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => json({ code: 'INVALID_VERIFICATION_TOKEN', message: 'Invalid or expired verification token' }, 400)));
    mount('/verify-email?token=expired');
    await userEvent.setup().click(screen.getByRole('button', { name: 'Confirm email' }));
    expect((await screen.findByRole('alert')).textContent).toContain('Invalid or expired');
    expect(screen.getByRole('link', { name: 'Request a new verification link' })).toBeTruthy();
  });

  it('displays unverified-account errors and disables submissions during rate limits', async () => {
    let limited = false;
    vi.stubGlobal('fetch', vi.fn(async () => limited
      ? new Response(JSON.stringify({ code: 'LOGIN_RATE_LIMITED' }), { status: 429, headers: { 'Retry-After': '60' } })
      : json({ code: 'EMAIL_NOT_VERIFIED' }, 403)));
    const user = userEvent.setup();
    mount();
    await user.type(screen.getByLabelText('Email'), alice.email);
    await user.type(screen.getByLabelText('Password'), 'password 1234');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect((await screen.findByRole('alert')).textContent).toContain('Confirm your email');
    limited = true;
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    const retry = await screen.findByRole('button', { name: /Try again in/ });
    expect((retry as HTMLButtonElement).disabled).toBe(true);
  });

  it('logs in, loads memberships, switches organizations, creates one, and revokes logout', async () => {
    let organizations = [org('one', 'Organization One'), org('two', 'Organization Two')];
    const calls: string[] = [];
    vi.stubGlobal('fetch', vi.fn(async (path: string, init: RequestInit) => {
      calls.push(path);
      if (path.endsWith('/login')) return json(auth());
      if (path.endsWith('/logout')) return new Response(null, { status: 204 });
      expect(new Headers(init.headers).get('Authorization')).toBe('Bearer jwt-alice');
      if (init.method === 'POST') {
        const values = JSON.parse(String(init.body));
        const created = { ...org('three', values.name), slug: values.slug };
        organizations = [...organizations, created];
        return json(created, 201);
      }
      return json(organizations);
    }));
    const user = userEvent.setup();
    const client = mount('/organizations');
    await user.type(screen.getByLabelText('Email'), alice.email);
    await user.type(screen.getByLabelText('Password'), 'a strong password 123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByRole('heading', { name: 'Organizations' })).toBeTruthy();
    await waitFor(() => expect((screen.getByRole('combobox', { name: 'Active organization' }) as HTMLSelectElement).value).toBe('one'));
    client.setQueryData([...organizationKeys.scope(alice.id, 'one'), 'private'], ['old workspace']);
    await user.selectOptions(screen.getByRole('combobox', { name: 'Active organization' }), 'two');
    expect(client.getQueryData([...organizationKeys.scope(alice.id, 'one'), 'private'])).toBeUndefined();
    await user.type(screen.getByLabelText('Organization name'), 'Organization Three');
    await user.type(screen.getByLabelText('Slug'), 'three');
    await user.click(screen.getByRole('button', { name: 'Create organization' }));
    expect(await screen.findByText(/Created Organization Three/)).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Select Organization Three' }));
    await user.click(screen.getByRole('link', { name: 'Overview' }));
    expect(await screen.findByRole('heading', { name: 'Console home' })).toBeTruthy();
    expect(screen.getByText('Alice Example')).toBeTruthy();
    expect(screen.getAllByText('Organization Three').length).toBeGreaterThan(0);
    await user.click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeTruthy();
    expect(calls).toContain('/api/auth/logout');
    expect(client.getQueryCache().getAll()).toHaveLength(0);
    expect(client.getMutationCache().getAll()).toHaveLength(0);
    expect(screen.queryByRole('combobox', { name: 'Active organization' })).toBeNull();
  });

  it('does not leak account queries, mutation data, or active organization across users', async () => {
    let currentUser = alice;
    vi.stubGlobal('fetch', vi.fn(async (path: string) => {
      if (path.endsWith('/login')) return json(auth(currentUser));
      return json(currentUser.id === alice.id ? [org('private-alice', 'Alice private organization')] : []);
    }));
    await authSession.login({ email: alice.email, password: 'password 1234' });
    const client = mount('/dashboard');
    await screen.findByText('Alice Example');
    await waitFor(() => expect((screen.getByRole('combobox', { name: 'Active organization' }) as HTMLSelectElement).value).toBe('private-alice'));
    client.setQueryData(['sensitive'], 'alice secret');
    currentUser = bob;
    await act(async () => { await authSession.login({ email: bob.email, password: 'password 1234' }); });
    await screen.findByText('Bob');
    expect(client.getQueryData(['sensitive'])).toBeUndefined();
    expect(client.getQueryData(organizationKeys.list(alice.id))).toBeUndefined();
    expect(screen.queryByText('Alice private organization')).toBeNull();
    await waitFor(() => expect((screen.getByRole('combobox', { name: 'Active organization' }) as HTMLSelectElement).value).toBe(''));
  });

  it('shows organization permission failures without logging the user out', async () => {
    vi.stubGlobal('fetch', vi.fn(async (path: string) => path.endsWith('/login') ? json(auth()) : json({}, 403)));
    await authSession.login({ email: alice.email, password: 'password 1234' });
    mount('/organizations');
    expect((await screen.findByRole('alert')).textContent).toContain('permission');
    expect(authSession.getSnapshot().status).toBe('authenticated');
  });

  it('shows duplicate-slug conflicts instead of adding an invented organization', async () => {
    vi.stubGlobal('fetch', vi.fn(async (path: string, init: RequestInit) => {
      if (path.endsWith('/login')) return json(auth());
      return init.method === 'POST' ? json({ code: 'ORGANIZATION_ALREADY_EXISTS', message: 'Organization slug already exists' }, 409) : json([]);
    }));
    await authSession.login({ email: alice.email, password: 'password 1234' });
    mount('/organizations');
    const user = userEvent.setup();
    await user.type(screen.getByLabelText('Organization name'), 'Duplicate');
    await user.type(screen.getByLabelText('Slug'), 'duplicate');
    await user.click(screen.getByRole('button', { name: 'Create organization' }));
    expect((await screen.findByRole('alert')).textContent).toContain('already exists');
    expect(screen.queryByRole('button', { name: 'Select Duplicate' })).toBeNull();
  });
});
