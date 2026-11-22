import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../auth/context/AuthProvider';
import { AuthSession } from '../auth/context/authSession';
import { apiClient } from '../src/shared/api/apiClient';
import { AppRoutes } from '../src/app/router/AppRouter';
import { createQueryClient } from '../src/app/providers/queryClient';

const stamps = { createdAt: '2026-11-22T00:00:00Z', updatedAt: '2026-11-22T00:00:00Z', version: 0 };
const initialProduct = { id: 'p1', organizationId: 'one', categoryId: 'c1', name: 'Cell', identifier: 'SKU', description: null, ...stamps };
const initialBatch = { id: 'b1', productId: 'p1', batchNumber: 'LOT', manufacturedAt: null, ...stamps };
const initialItem = { id: 'i1', productId: 'p1', batchId: 'b1', serialNumber: 'SERIAL', ...stamps };
type RecordData = Record<string, unknown>;
let records: Record<string, RecordData[]>;
let failure = 0;
let delayed: ((response: Response) => void) | undefined;
let delayMethod = '';
let categoryCode = 'BATTERY';
let categoryActive = true;
const calls: { path: string; method: string; body: RecordData; signal?: AbortSignal | null }[] = [];
const json = (value: unknown, status = 200) => new Response(JSON.stringify(value), { status });
beforeEach(() => {
  records = { products: [{ ...initialProduct }], 'product-batches': [{ ...initialBatch }], 'product-items': [{ ...initialItem }], 'battery-product-data': [] };
  failure = 0; delayed = undefined; delayMethod = ''; calls.length = 0;
  categoryCode = 'BATTERY'; categoryActive = true;
  // jsdom has no native modal/top-layer implementation. Browser focus is audited separately.
  HTMLDialogElement.prototype.showModal = function () { this.setAttribute('open', ''); };
  HTMLDialogElement.prototype.close = function () { this.removeAttribute('open'); };
  vi.stubGlobal('fetch', vi.fn(async (path: string, init: RequestInit) => {
    const method = init.method ?? 'GET';
    const body = init.body ? JSON.parse(String(init.body)) : {};
    calls.push({ path, method, body, signal: init.signal });
    if (path.endsWith('/login')) return json({ accessToken: 'test-token', tokenType: 'Bearer', expiresIn: 900, user: { id: 'u1', email: 'audit@example.com', firstName: 'Audit', lastName: null } });
    if (path === '/api/organizations') return json(['one', 'two'].map(id => ({ id, name: id, slug: id, ...stamps })));
    if (path === '/api/productscategory') return json([{ id: 'c1', code: categoryCode, name: 'Battery', active: categoryActive, createdAt: stamps.createdAt }]);
    if (method === delayMethod) return new Promise<Response>(resolve => { delayed = resolve; });
    if (failure) return json({ code: 'AUDIT_ERROR', message: failure === 409 ? 'Related records prevent deletion' : 'Record not found' }, failure);
    const url = new URL(path, 'http://localhost');
    const [, , entity, id] = url.pathname.split('/');
    const data = records[entity];
    if (!data) throw new Error(`Unexpected request: ${path}`);
    if (method === 'POST') {
      const created = { ...stamps, id: entity === 'products' ? 'p2' : entity === 'product-batches' ? 'b2' : entity === 'product-items' ? 'i2' : 'battery', productId: 'p1', ...body };
      data.push(created); return json(created, 201);
    }
    const index = data.findIndex(record => record.id === id);
    if (method === 'PUT') { data[index] = { ...data[index], ...body }; return json(data[index]); }
    if (method === 'DELETE') { data.splice(index, 1); return new Response(null, { status: 204 }); }
    if (entity === 'products' && url.searchParams.get('organizationId') === 'two') return id ? json({ ...initialProduct, organizationId: 'two', name: 'Other tenant' }) : json([]);
    return id ? json(data[index]) : json(data);
  }));
});
afterEach(() => vi.unstubAllGlobals());
async function mount(path = '/products/p1') {
  const session = new AuthSession(apiClient);
  session.expire();
  await session.login({ email: 'audit@example.com', password: 'test password' });
  const client = createQueryClient();
  render(<QueryClientProvider client={client}><AuthProvider session={session}><MemoryRouter initialEntries={[path]}><AppRoutes /></MemoryRouter></AuthProvider></QueryClientProvider>);
  await screen.findByRole('option', { name: 'one' });
  return client;
}
const click = async (name: string) => userEvent.setup().click(await screen.findByRole('button', { name }));
async function fill(label: string, value: string) {
  const user = userEvent.setup(); const field = screen.getByLabelText(label);
  await user.clear(field); if (value) await user.type(field, value);
}
async function remove(name: string) {
  await click('Delete');
  await fill(`Type ${name} to confirm`, name);
  await click('Confirm deletion');
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
}

it('creates, validates, edits and deletes a product, refreshing list and detail caches', async () => {
  records.products = [];
  await mount('/products');
  await screen.findByText(/No products yet/);
  await click('Create product');
  const form = await screen.findByRole('form', { name: 'Create product' });
  await userEvent.setup().click(within(form).getByRole('button', { name: 'Create product' }));
  await waitFor(() => expect(screen.getByLabelText('Product name').getAttribute('aria-invalid')).toBe('true'));
  expect(calls.filter(call => call.method === 'POST' && call.path === '/api/products')).toHaveLength(0);
  await fill('Product name', 'New cell'); await fill('Identifier', 'NEW');
  await userEvent.setup().selectOptions(screen.getByLabelText('Category'), 'c1');
  await userEvent.setup().click(within(form).getByRole('button', { name: 'Create product' }));
  await screen.findByRole('heading', { name: 'New cell' });
  await click('Edit product'); await fill('Product name', 'Updated cell'); await click('Save changes');
  await screen.findByRole('heading', { name: 'Updated cell' });
  await remove('Updated cell');
  await screen.findByText(/No products yet/);
});

it('creates, updates and deletes battery data without losing decimal precision', async () => {
  await mount('/products/p1/battery');
  await screen.findByText(/No battery data/); await click('Add battery data');
  await fill('Chemistry', 'LFP'); await fill('Nominal voltage (V)', '0');
  await fill('Capacity (Ah)', '9999999999999.999999'); await fill('Energy (Wh)', '42.00');
  const form = screen.getByRole('form', { name: 'Battery data' });
  await userEvent.setup().click(within(form).getByRole('button', { name: 'Add battery data' }));
  await screen.findByText('Enter a positive value.');
  await fill('Nominal voltage (V)', '3.600001');
  await userEvent.setup().click(within(form).getByRole('button', { name: 'Add battery data' }));
  await screen.findByText('9999999999999.999999');
  expect(calls.find(call => call.path === '/api/battery-product-data' && call.method === 'POST')?.body).toMatchObject({ nominalVoltage: '3.600001', capacityAh: '9999999999999.999999', energyWh: '42.00', organizationId: 'one', productId: 'p1' });
  await click('Edit battery data'); await fill('Chemistry', 'NMC'); await click('Save changes');
  await screen.findByText('NMC'); await remove('battery data for SKU'); await screen.findByText(/No battery data/);
});

it('creates and edits batches and items, follows parent links and refreshes after deletion', async () => {
  records['product-batches'] = []; records['product-items'] = [];
  await mount('/products/p1/batches'); await screen.findByText(/No batches yet/);
  await click('Create batch'); await fill('Batch number', 'NEW LOT');
  await userEvent.setup().click(within(screen.getByRole('form', { name: 'Create batch' })).getByRole('button', { name: 'Create batch' }));
  await screen.findByRole('heading', { name: 'Batch NEW LOT' });
  await click('Edit batch'); await fill('Batch number', 'EDIT LOT'); await click('Save changes');
  await screen.findByRole('heading', { name: 'Batch EDIT LOT' });
  await screen.findByText(/No product items/); await click('Create item'); await fill('Serial number', 'NEW SERIAL');
  await userEvent.setup().click(within(screen.getByRole('form', { name: 'Create item' })).getByRole('button', { name: 'Create item' }));
  await screen.findByRole('heading', { name: 'Item NEW SERIAL' });
  await click('Edit item'); await fill('Serial number', 'EDIT SERIAL'); await click('Save changes');
  await screen.findByRole('heading', { name: 'Item EDIT SERIAL' });
  await remove('EDIT SERIAL'); await screen.findByRole('heading', { name: 'Batch EDIT LOT' });
  await screen.findByText(/No product items/); await remove('EDIT LOT'); await screen.findByText(/No batches yet/);
});

it.each([403, 404, 409])('renders %s and can retry without ending the session', async status => {
  failure = status; await mount('/products');
  expect((await screen.findByRole('alert')).textContent).toContain(status === 403 ? 'permission' : status === 404 ? 'Record not found' : 'Related records');
  failure = 0; await click('Retry'); await screen.findByRole('link', { name: 'Cell' });
  expect(screen.getByRole('button', { name: 'Sign out' })).toBeTruthy();
});

it('requires exact delete confirmation, allows cancel/Escape, retains conflicts and blocks dismissal while pending', async () => {
  await mount(); await click('Delete');
  expect((screen.getByRole('button', { name: 'Confirm deletion' }) as HTMLButtonElement).disabled).toBe(true);
  await fill('Type Cell to confirm', 'cell');
  expect((screen.getByRole('button', { name: 'Confirm deletion' }) as HTMLButtonElement).disabled).toBe(true);
  await click('Cancel'); expect(screen.queryByRole('dialog')).toBeNull();
  await click('Delete'); fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }));
  expect(screen.queryByRole('dialog')).toBeNull();
  await click('Delete'); await fill('Type Cell to confirm', 'Cell'); failure = 409; await click('Confirm deletion');
  await screen.findByRole('alert'); expect(screen.getByRole('dialog')).toBeTruthy();
  failure = 0; delayMethod = 'DELETE'; await click('Confirm deletion');
  await waitFor(() => expect(delayed).toBeDefined());
  expect((screen.getByRole('button', { name: 'Cancel' }) as HTMLButtonElement).disabled).toBe(true);
  fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }));
  expect(screen.getByRole('dialog')).toBeTruthy();
  records.products = []; await act(async () => delayed!(new Response(null, { status: 204 })));
  await screen.findByText(/No products yet/);
});

it('aborts an old workspace mutation and clears cached data on organization change', async () => {
  const client = await mount(); await click('Edit product'); await fill('Product name', 'Late update');
  delayMethod = 'PUT'; await click('Save changes'); await waitFor(() => expect(delayed).toBeDefined());
  const pending = calls.find(call => call.method === 'PUT')!;
  await userEvent.setup().selectOptions(screen.getByRole('combobox', { name: 'Active organization' }), 'two');
  await screen.findByText(/No products yet/);
  expect(calls.some(call => call.path === '/api/products?organizationId=two')).toBe(true);
  expect(pending.signal?.aborted).toBe(true);
  expect(client.getQueryCache().getAll().some(query => query.queryKey[3] === 'one')).toBe(false);
  await act(async () => delayed!(json({ ...initialProduct, name: 'Late update' })));
  expect(screen.queryByRole('heading', { name: 'Late update' })).toBeNull();
  expect(screen.queryByRole('form', { name: 'Edit product' })).toBeNull();
});

it('announces loading before resolving an empty catalog', async () => {
  delayMethod = 'GET'; await mount('/products');
  expect(await screen.findByRole('status')).toBeTruthy();
  await act(async () => delayed!(json([])));
  await screen.findByText(/No products yet/);
});

it.each([403, 404, 409])('keeps entered values after a failed %s edit and allows retry', async status => {
  await mount(); await click('Edit product'); await fill('Product name', 'Retry name');
  failure = status; await click('Save changes'); await screen.findByRole('alert');
  expect((screen.getByLabelText('Product name') as HTMLInputElement).value).toBe('Retry name');
  expect(records.products[0].name).toBe('Cell');
  failure = 0; await click('Save changes'); await screen.findByRole('heading', { name: 'Retry name' });
});

it('does not request battery data for a non-battery category', async () => {
  categoryCode = 'TEXTILE'; await mount('/products/p1/battery');
  await screen.findByText(/Battery data is available only/);
  expect(calls.some(call => call.path.startsWith('/api/battery-product-data'))).toBe(false);
  expect(screen.queryByRole('button', { name: 'Add battery data' })).toBeNull();
});

it('disables creation when there are no active categories', async () => {
  categoryActive = false; await mount('/products'); await click('Create product');
  await screen.findByText(/No active categories/);
  expect((within(screen.getByRole('form', { name: 'Create product' })).getByRole('button', { name: 'Create product' }) as HTMLButtonElement).disabled).toBe(true);
});
