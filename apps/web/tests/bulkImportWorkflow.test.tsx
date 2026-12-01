import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { createMemoryRouter, Outlet, RouterProvider } from 'react-router';
import { MappingForm } from '../src/bulkImport/MappingForm';
import { BulkImportPage, ImportJobPage } from '../src/bulkImport/BulkImportPages';
import { bulkImportApi } from '../src/bulkImport/bulkImportApi';
import { applyRecommendations } from '../src/bulkImport/recommendations';
import { mappingProblems, mappingTargets } from '../src/bulkImport/bulkImportTypes';
import type { BulkImportJob } from '../src/bulkImport/bulkImportTypes';
import { recentImportJob, rememberImportJob } from '../src/bulkImport/recentImportJob';
import { UnsavedChangesProvider } from '../src/shared/UnsavedChanges';
import { useUnsavedChanges } from '../src/shared/unsavedChangesContext';
import { ApiError } from '../src/shared/api/apiClient';

vi.mock('../auth/hooks/useAuth', () => ({ useAuth: () => ({ user: { id: 'user' } }) }));
vi.mock('../src/organizations/useOrganization', () => ({ useOrganization: () => ({ activeOrganization: { id: 'org' } }) }));
vi.mock('../src/access/access', () => ({ usePermissions: () => ({ canEdit: true }) }));

const id = '11111111-1111-4111-8111-111111111111';
const job: BulkImportJob = { id, status: 'QUEUED', totalRows: null, processedRows: 0, errorCode: null, createdAt: '2026-01-01T10:00:00Z', startedAt: null, completedAt: null };
const version = { id: 'version', schemaId: 'schema', versionNumber: 1, createdAt: '2026-01-01', definition: { type: 'object', properties: { capacity: { type: 'number' } } } };
const headers = ['SKU', 'Name', 'Capacity', 'Note'];
const suggestions = [{ source: 'SKU', target: 'product.identifier' }, { source: 'Name', target: 'product.name' }, { source: 'Capacity', target: 'passport.capacity' }];
const file = new File(['SKU,Name,Capacity,Note\nA,B,100,keep'], 'products.csv', { type: 'text/csv' });
function Editor() {
  const { markSaved } = useUnsavedChanges(true);
  return <MappingForm file={file} categoryId="category" version={version} preview={{ header: { headers, errors: [] }, rows: [{ rowNumber: 2, values: ['A', 'B', '100', 'keep'], errors: [] }], errors: [] }} setBusy={() => undefined} markSaved={markSaved} />;
}
const clients: QueryClient[] = [];
function mount(path = '/edit') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  clients.push(client);
  const router = createMemoryRouter([{ element: <UnsavedChangesProvider><Outlet /></UnsavedChangesProvider>, children: [
    { path: '/edit', element: <Editor /> }, { path: '/bulk-imports', element: <BulkImportPage /> }, { path: '/bulk-imports/jobs/:jobId', element: <ImportJobPage /> },
  ] }], { initialEntries: [path] });
  render(<QueryClientProvider client={client}><RouterProvider router={router} /></QueryClientProvider>);
  return router;
}
async function ready() {
  const user = userEvent.setup();
  await user.selectOptions(screen.getByLabelText('Product identifier / SKU (required)'), 'SKU');
  await user.selectOptions(screen.getByLabelText('Product name (required)'), 'Name');
  await user.click(screen.getByRole('checkbox'));
  return user;
}
beforeEach(() => {
  const values = new Map<string, string>();
  vi.stubGlobal('localStorage', { getItem: (key: string) => values.get(key) ?? null, setItem: (key: string, value: string) => { values.set(key, value); } });
});
afterEach(() => { clients.splice(0).forEach(client => client.clear()); vi.unstubAllGlobals(); vi.useRealTimers(); });

describe('Bulk import workflow', () => {
  it('explains invalid submission without sending a POST; used CSV columns cannot be reused and changes revoke confirmation', async () => {
    const submit = vi.spyOn(bulkImportApi, 'submit'); mount();
    const button = screen.getByRole('button', { name: 'Submit import job' }) as HTMLButtonElement;
    expect(button.disabled).toBe(true);
    expect(screen.getByText('Select a source column for product.identifier.')).toBeTruthy();
    expect(screen.getByText(/Mapping confirmation required/)).toBeTruthy();
    await userEvent.setup().click(button); expect(submit).not.toHaveBeenCalled();
    const user = await ready(); expect(button.disabled).toBe(false);
    expect((screen.getAllByRole('option', { name: 'SKU (already mapped)' })[0] as HTMLOptionElement).disabled).toBe(true);
    await user.selectOptions(screen.getByLabelText('Product name (required)'), 'Note');
    expect(button.disabled).toBe(true);
    expect((screen.getByLabelText('Product name (required)') as HTMLSelectElement).value).toBe('Note');
    expect((screen.getByRole('checkbox') as HTMLInputElement).checked).toBe(false);
  });

  it('derives Applied and progress from dropdown values, safely applies all, and confirms reset', async () => {
    vi.spyOn(bulkImportApi, 'suggest').mockResolvedValue({ suggestions, unmappedHeaders: ['Note'] });
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false); mount(); const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Suggest mapping with AI' }));
    await user.click(await screen.findByRole('button', { name: 'Apply recommendation for SKU' }));
    expect((screen.getByLabelText('Product identifier / SKU (required)') as HTMLSelectElement).value).toBe('SKU');
    expect(screen.getByText('1 of 3 recommendations applied.')).toBeTruthy();
    await user.selectOptions(screen.getByLabelText('Product identifier / SKU (required)'), '');
    await user.selectOptions(screen.getByLabelText('Capacity (passport)'), 'SKU');
    expect(screen.getByText('0 of 3 recommendations applied.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Apply all recommendations' }));
    expect((screen.getByLabelText('Capacity (passport)') as HTMLSelectElement).value).toBe('SKU');
    expect((screen.getByLabelText('Product identifier / SKU (required)') as HTMLSelectElement).value).toBe('');
    expect((screen.getByLabelText('Product name (required)') as HTMLSelectElement).value).toBe('Name');
    expect(screen.getByText('1 of 3 recommendations applied.')).toBeTruthy();
    expect((screen.getByRole('progressbar') as HTMLProgressElement).value).toBe(1);
    await user.click(screen.getByRole('button', { name: 'Reset mapping' }));
    expect(confirm).toHaveBeenCalled(); expect((screen.getByLabelText('Product name (required)') as HTMLSelectElement).value).toBe('Name');
    confirm.mockReturnValue(true); await user.click(screen.getByRole('button', { name: 'Reset mapping' }));
    expect((screen.getByLabelText('Product name (required)') as HTMLSelectElement).value).toBe('');
    expect(screen.getByText('0 of 3 recommendations applied.')).toBeTruthy();
  });

  it('submits multipart POST once, handles HTTP 202, saves the ID and navigates past the real unsaved guard', async () => {
    let accept!: (response: Response) => void;
    const fetch = vi.fn(() => new Promise<Response>(resolve => { accept = resolve; })); vi.stubGlobal('fetch', fetch);
    vi.spyOn(bulkImportApi, 'job').mockResolvedValue(job);
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    const router = mount(); const user = await ready();
    await user.dblClick(screen.getByRole('button', { name: 'Submit import job' }));
    expect(await screen.findByText('Submitting import job...')).toBeTruthy();
    expect(screen.getByText('Uploading CSV and waiting for server confirmation.')).toBeTruthy();
    expect(fetch).toHaveBeenCalledTimes(1);
    const [url, options] = fetch.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toContain('/api/bulk-imports?'); expect(options.method).toBe('POST');
    expect((options.body as FormData).get('file')).toBeInstanceOf(File);
    expect((options.body as FormData).get('mapping')).toBeInstanceOf(Blob);
    await act(async () => accept(new Response(JSON.stringify(job), { status: 202 })));
    await screen.findByRole('heading', { name: 'Import job status' });
    expect(router.state.location.pathname).toBe(`/bulk-imports/jobs/${id}`);
    expect(confirm).not.toHaveBeenCalled(); expect(recentImportJob('user', 'org')).toBe(id);
    expect(screen.getByText(/Your import job has been accepted by the server/)).toBeTruthy();
    expect(screen.getByText('Your import has been accepted and is waiting to be processed.')).toBeTruthy();
  });

  it.each([new ApiError(0, 'NETWORK_ERROR', 'Network error'), new ApiError(408, 'TIMEOUT', 'Timeout'), new ApiError(500, 'SERVER_ERROR', 'Error')])('keeps an uncertain result locked and never retries automatically (%s)', async error => {
    const submit = vi.spyOn(bulkImportApi, 'submit').mockRejectedValue(error); mount(); const user = await ready();
    await user.click(screen.getByRole('button', { name: 'Submit import job' }));
    await screen.findByText(/The submission outcome is unknown/);
    expect((screen.getByRole('button', { name: 'Submit import job' }) as HTMLButtonElement).disabled).toBe(true);
    expect(submit).toHaveBeenCalledTimes(1); expect(recentImportJob('user', 'org')).toBeNull();
  });

  it('unlocks a rejected 400 submission for correction', async () => {
    vi.spyOn(bulkImportApi, 'submit').mockRejectedValue(new ApiError(400, 'INVALID_MAPPING', 'Unsupported mapping'));
    mount(); const user = await ready(); await user.click(screen.getByRole('button', { name: 'Submit import job' }));
    await screen.findByText('Unsupported mapping');
    expect((screen.getByRole('button', { name: 'Submit import job' }) as HTMLButtonElement).disabled).toBe(false);
    expect(screen.queryByText(/The submission outcome is unknown/)).toBeNull();
  });

  it('polls QUEUED to RUNNING to COMPLETED, then stops', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const getJob = vi.spyOn(bulkImportApi, 'job').mockResolvedValueOnce(job).mockResolvedValueOnce({ ...job, status: 'RUNNING' }).mockResolvedValue({ ...job, status: 'COMPLETED', totalRows: 2, processedRows: 2 });
    mount(`/bulk-imports/jobs/${id}`);
    await screen.findByText('Your import has been accepted and is waiting to be processed.');
    await act(async () => { await vi.advanceTimersByTimeAsync(3100); });
    await screen.findByText('Your CSV file is being processed.');
    await act(async () => { await vi.advanceTimersByTimeAsync(3100); });
    await screen.findByText(/Import completed successfully/);
    const calls = getJob.mock.calls.length;
    await act(async () => { await vi.advanceTimersByTimeAsync(9000); });
    expect(getJob).toHaveBeenCalledTimes(calls);
    expect(screen.queryByRole('progressbar')).toBeNull();
  });

  it('retains the last known status on polling errors and recovers on explicit retry', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const getJob = vi.spyOn(bulkImportApi, 'job').mockResolvedValueOnce(job).mockRejectedValueOnce(new Error('Offline')).mockResolvedValue({ ...job, status: 'FAILED', errorCode: 'IMPORT_FILE_ERROR' });
    mount(`/bulk-imports/jobs/${id}`); await screen.findByRole('heading', { name: 'QUEUED' });
    await act(async () => { await vi.advanceTimersByTimeAsync(3100); });
    await screen.findByText(/Last known status/);
    expect(screen.getByText(/This does not mean the import failed/)).toBeTruthy();
    await act(async () => { await vi.advanceTimersByTimeAsync(9000); }); expect(getJob).toHaveBeenCalledTimes(2);
    await act(async () => screen.getByRole('button', { name: /Retry/i }).click());
    await screen.findByText('IMPORT_FILE_ERROR');
    expect(screen.getByText(/server could not read the uploaded file/)).toBeTruthy();
  });

  it('reopens the saved job from the import page after remount', async () => {
    rememberImportJob('user', 'org', id); vi.spyOn(bulkImportApi, 'job').mockResolvedValue(job);
    mount('/bulk-imports'); await userEvent.setup().click(screen.getByRole('link', { name: 'Reopen last accepted job on this browser' }));
    await screen.findByRole('heading', { name: 'Import job status' });
  });
});

describe('Mapping safety and job recovery', () => {
  it('skips unsupported, ambiguous and original-header conflicts without mutating input', () => {
    const rows = ['A', 'B', 'capacity'].map(source => ({ source, target: '' }));
    const targets = mappingTargets(version.definition);
    expect(applyRecommendations(rows, targets, [{ source: 'A', target: 'passport.capacity' }])).toEqual(rows);
    expect(applyRecommendations(rows, targets, [{ source: 'A', target: 'product.name' }, { source: 'B', target: 'product.name' }, { source: 'capacity', target: 'passport.unknown' }])).toEqual(rows);
    expect(mappingProblems([{ source: 'A', target: 'passport.unknown' }], ['A'], targets)).toContain('Unsupported target: passport.unknown');
  });
  it('isolates saved IDs by user and organization and tolerates blocked storage', () => {
    expect(rememberImportJob('user', 'org', id)).toBe(true);
    expect(recentImportJob('other', 'org')).toBeNull(); expect(recentImportJob('user', 'other')).toBeNull();
    expect(rememberImportJob('user', 'org', 'invalid')).toBe(false);
    vi.spyOn(localStorage, 'setItem').mockImplementation(() => { throw new Error('Blocked'); });
    expect(rememberImportJob('user', 'org', id)).toBe(false);
  });
});
