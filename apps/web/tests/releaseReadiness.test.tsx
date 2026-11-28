import { afterEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { EditorFields } from '../src/passports/DraftForms';
import { CsvSource, ProductSource } from '../src/passports/CreationSources';
import { passportApi } from '../src/passports/passportApi';
import { bulkImportApi } from '../src/bulkImport/bulkImportApi';
import { catalogApi } from '../src/catalog/catalogApi';
import { apiClient } from '../src/shared/api/apiClient';
import type { DraftEditorValues } from '../src/passports/passportTypes';
import type { Product } from '../src/catalog/catalogTypes';
import type { JsonObject } from '../src/shared/json';

vi.mock('../src/passports/usePassports', async () => {
  const { useMutation } = await import('@tanstack/react-query');
  return {
    usePassportScope: () => ({ organizationId: 'org', key: ['release-audit'] }),
    usePassportMutation: (operation: (value: unknown, signal: AbortSignal) => Promise<unknown>, done?: (value: unknown) => void) => useMutation({ mutationFn: (value: unknown) => operation(value, new AbortController().signal), onSuccess: done }),
  };
});
afterEach(() => vi.restoreAllMocks());
const product = { id: 'product', categoryId: 'category', name: 'Battery', identifier: 'B1', description: null } as Product;
function wrap(element: React.ReactNode) {
  return render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })}>{element}</QueryClientProvider>);
}
function Editor({ initial }: { initial: string }) {
  const form = useForm<DraftEditorValues>({ defaultValues: { title: 'Audit', json: initial } });
  const [pending, setPending] = useState(false);
  return <EditorFields form={form} disabled={false} schemaVersionId="version" pendingNumber={pending} onPendingChange={setPending} />;
}
function schema(definition: JsonObject) {
  vi.spyOn(passportApi, 'schemaVersion').mockResolvedValue({ id: 'version', schemaId: 'schema', versionNumber: 1, definition, createdAt: '2026-11-28' });
}

describe('Release audit: editor safety and error recovery', () => {
  it('preserves precise numbers and nested custom properties across Form / JSON switches', async () => {
    schema({ type: 'object', properties: { model: { type: 'string' } } });
    wrap(<Editor initial={'{"model":"A","custom":{"reference":"00123"},"capacity":1234567890123.123456}'} />);
    const user = userEvent.setup();
    await user.type(await screen.findByLabelText('model'), 'B');
    await user.click(screen.getByRole('button', { name: 'Advanced JSON' }));
    const text = (screen.getByLabelText('JSON data') as HTMLTextAreaElement).value;
    expect(text).toContain('1234567890123.123456'); expect(text).toContain('00123'); expect(text).toContain('AB');
    await user.click(screen.getByRole('button', { name: 'Form' }));
    expect((await screen.findByLabelText('reference') as HTMLInputElement).value).toBe('00123');
  });

  it('keeps malformed JSON text and blocks switching to Form until corrected', async () => {
    schema({ type: 'object', properties: { model: { type: 'string' } } });
    wrap(<Editor initial="{}" />);
    const user = userEvent.setup(); await screen.findByLabelText('model');
    await user.click(screen.getByRole('button', { name: 'Advanced JSON' }));
    await user.clear(screen.getByLabelText('JSON data')); await user.paste('{"custom":');
    expect((screen.getByRole('button', { name: 'Form' }) as HTMLButtonElement).disabled).toBe(true);
    expect((screen.getByLabelText('JSON data') as HTMLTextAreaElement).value).toBe('{"custom":');
  });

  it('blocks mode switching while a numeric edit is incomplete', async () => {
    schema({ type: 'object', properties: { capacity: { type: 'number' } } });
    wrap(<Editor initial="{}" />);
    await userEvent.setup().type(await screen.findByLabelText('capacity'), '-');
    expect((screen.getByRole('button', { name: 'Advanced JSON' }) as HTMLButtonElement).disabled).toBe(true);
    expect(screen.getByText(/Finish this JSON number/)).toBeTruthy();
  });

  it('escapes malicious custom values and exposes required-field guidance', async () => {
    schema({ type: 'object', properties: { model: { type: 'string' } }, required: ['model'] });
    const { container } = wrap(<Editor initial={'{"custom":"<img src=x onerror=alert(1)>"}'} />);
    expect(await screen.findByText('Required field is missing.')).toBeTruthy();
    expect(container.querySelector('img')).toBeNull();
    expect((screen.getByLabelText('custom') as HTMLInputElement).value).toContain('<img');
  });

  it('does not discard a custom property when removal confirmation is cancelled', async () => {
    schema({ type: 'object', properties: {} });
    vi.spyOn(window, 'confirm').mockReturnValue(false);
    wrap(<Editor initial={'{"factory":"keep"}'} />);
    await screen.findByLabelText('factory');
    await userEvent.setup().click(screen.getByRole('button', { name: 'Remove field' }));
    expect((screen.getByLabelText('factory') as HTMLInputElement).value).toBe('keep');
  });

  it('blocks single-product import when the CSV has two data rows', async () => {
    vi.spyOn(bulkImportApi, 'preview').mockResolvedValue({ header: { headers: ['A'], errors: [] }, rows: [{ rowNumber: 2, values: ['one'], errors: [] }, { rowNumber: 3, values: ['two'], errors: [] }], errors: [] });
    const apply = vi.fn(); const post = vi.spyOn(apiClient, 'post');
    wrap(<CsvSource product={product} schemaVersionId="version" schema={{}} apply={apply} />);
    await userEvent.setup().upload(screen.getByLabelText('Passport CSV file'), new File(['A\none\ntwo'], 'two.csv', { type: 'text/csv' }));
    expect(await screen.findByText('Choose a valid CSV containing exactly one data row.')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Review mapped data' })).toBeNull();
    expect(apply).not.toHaveBeenCalled(); expect(post).not.toHaveBeenCalled();
  });

  it('retains mappings after a conversion error and does not apply data', async () => {
    vi.spyOn(bulkImportApi, 'preview').mockResolvedValue({ header: { headers: ['Capacity'], errors: [] }, rows: [{ rowNumber: 2, values: ['NaN'], errors: [] }], errors: [] });
    vi.spyOn(apiClient, 'post').mockRejectedValue(new Error('Invalid number'));
    const apply = vi.fn();
    wrap(<CsvSource product={product} schemaVersionId="version" schema={{ properties: { capacity: { type: 'number' } } }} apply={apply} />);
    const user = userEvent.setup();
    await user.upload(screen.getByLabelText('Passport CSV file'), new File(['Capacity\nNaN'], 'one.csv', { type: 'text/csv' }));
    await user.selectOptions(await screen.findByLabelText('Capacity'), 'passport.capacity');
    await user.click(screen.getByRole('button', { name: 'Review mapped data' }));
    await screen.findByRole('alert');
    expect((screen.getByLabelText('Capacity') as HTMLSelectElement).value).toBe('passport.capacity');
    expect(apply).not.toHaveBeenCalled();
  });

  it('shows a retry action and prevents prefill when Product Data cannot be loaded', async () => {
    vi.spyOn(catalogApi, 'batteryData').mockRejectedValue(new Error('Unavailable'));
    const apply = vi.fn();
    wrap(<ProductSource product={product} schema={{ properties: { name: { type: 'string' } } }} apply={apply} />);
    await screen.findByRole('button', { name: 'Retry' });
    await waitFor(() => expect((screen.getByRole('button', { name: 'Confirm prefill into empty fields' }) as HTMLButtonElement).disabled).toBe(true));
    expect(apply).not.toHaveBeenCalled();
  });
});
