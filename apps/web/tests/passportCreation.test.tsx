import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router';
import { DynamicForm } from '../src/passports/DynamicForm';
import { PassportWizard } from '../src/passports/PassportWizard';
import { CsvSource } from '../src/passports/CreationSources';
import { bulkImportApi } from '../src/bulkImport/bulkImportApi';
import { apiClient } from '../src/shared/api/apiClient';
import { passportApi } from '../src/passports/passportApi';
import { fillMissing, productPrefill } from '../src/passports/creationData';
import { parseJson, stringifyJson } from '../src/shared/json';
import type { Product, BatteryData } from '../src/catalog/catalogTypes';

vi.mock('../src/passports/usePassports', async () => {
  const { useMutation } = await import('@tanstack/react-query');
  return {
    usePassportScope: () => ({ organizationId: 'org', key: ['org'] }),
    usePassportMutation: (operation: (value: unknown, signal: AbortSignal) => Promise<unknown>, done: (value: unknown) => void) => useMutation({ mutationFn: (value: unknown) => operation(value, new AbortController().signal), onSuccess: done }),
  };
});
vi.mock('../src/shared/unsavedChangesContext', () => ({ useUnsavedChanges: () => ({ markSaved: vi.fn(), confirmDiscard: () => true }) }));
const product = { id: 'product', categoryId: 'category', name: 'Battery', identifier: 'B1', description: null } as Product;

describe('Passport creation', () => {
  it('requires explicit AI mapping review and import confirmation before applying CSV data', async () => {
    vi.spyOn(bulkImportApi, 'preview').mockResolvedValue({ header: { headers: ['Capacity', 'Factory'], errors: [] }, rows: [{ rowNumber: 2, values: ['100', '00123'], errors: [] }], errors: [] });
    vi.spyOn(bulkImportApi, 'suggest').mockResolvedValue({ suggestions: [{ source: 'Capacity', target: 'passport.capacityAh' }], unmappedHeaders: ['Factory'] });
    const convert = vi.spyOn(apiClient, 'post').mockResolvedValue({ capacityAh: 100, Factory: '00123' });
    const apply = vi.fn();
    render(<QueryClientProvider client={new QueryClient()}><CsvSource product={product} schemaVersionId="version" schema={{ properties: { capacityAh: { type: 'number' } } }} apply={apply} /></QueryClientProvider>);
    const user = userEvent.setup();
    await user.upload(screen.getByLabelText('Passport CSV file'), new File(['Capacity,Factory\n100,00123'], 'one.csv', { type: 'text/csv' }));
    await user.click(await screen.findByRole('button', { name: 'Suggest mappings with AI' }));
    await screen.findByText('Suggested mappings — review before applying');
    expect((screen.getByLabelText('Capacity') as HTMLSelectElement).value).toBe('');
    expect(apply).not.toHaveBeenCalled(); expect(convert).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Use reviewed suggestions' }));
    expect((screen.getByLabelText('Capacity') as HTMLSelectElement).value).toBe('passport.capacityAh');
    await user.click(screen.getByRole('button', { name: 'Review mapped data' }));
    await screen.findByRole('button', { name: 'Confirm import into empty fields' });
    expect(apply).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Confirm import into empty fields' }));
    expect(apply).toHaveBeenCalledWith({ capacityAh: 100, Factory: '00123' });
    convert.mockRestore();
  });
  it('prefills only explicit compatible fields and preserves exact numbers and existing values', () => {
    const battery = { chemistry: 'LFP', capacityAh: '1234567890123.123456', nominalVoltage: '3.2', energyWh: '100' } as BatteryData;
    const schema = { properties: { chemistry: { type: 'string' }, capacityAh: { type: 'number' }, nominalVoltage: { type: 'string' }, model: { type: 'string' } } };
    const prefill = productPrefill(schema, product, battery);
    expect(Object.keys(prefill)).toEqual(['chemistry', 'capacityAh']);
    expect(stringifyJson(prefill)).toContain('1234567890123.123456');
    expect(fillMissing({ chemistry: '', capacityAh: null, custom: false }, prefill)).toEqual({ chemistry: '', capacityAh: null, custom: false });
    expect(Object.hasOwn(fillMissing({}, parseJson('{"__proto__":"retained"}') as never), '__proto__')).toBe(true);
  });

  it('lets users edit additional fields without dropping schema fields or nested custom data', async () => {
    const change = vi.fn();
    render(<DynamicForm schema={{ type: 'object', properties: { chemistry: { type: 'string' } }, additionalProperties: false }} value={{ chemistry: 'LFP', factoryCode: 'A', nested: { note: 'keep' } }} onChange={change} disabled={false} onPendingChange={vi.fn()} />);
    expect(screen.getByText(/validation and publication will fail/)).toBeTruthy();
    await userEvent.setup().type(screen.getByLabelText('factoryCode'), 'B');
    expect(change).toHaveBeenLastCalledWith({ chemistry: 'LFP', factoryCode: 'AB', nested: { note: 'keep' } });
  });

  it('uses the form before creation and creates only a draft for the existing product after confirmation', async () => {
    vi.spyOn(passportApi, 'schemas').mockResolvedValue([{ id: 'schema', categoryId: 'category', code: 'battery', name: 'Battery template' }] as never);
    vi.spyOn(passportApi, 'schema').mockResolvedValue({ id: 'schema', name: 'Battery template' } as never);
    const version = { id: 'version', schemaId: 'schema', versionNumber: 2, createdAt: '2026-01-01', definition: { type: 'object', properties: { chemistry: { type: 'string' } }, required: ['chemistry'] } };
    vi.spyOn(passportApi, 'schemaVersions').mockResolvedValue([version]);
    vi.spyOn(passportApi, 'schemaVersion').mockResolvedValue(version);
    const create = vi.spyOn(passportApi, 'createProductDraft').mockResolvedValue({ id: 'draft', passportId: 'passport', data: { chemistry: 'LFP' } } as never);
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(<QueryClientProvider client={client}><MemoryRouter><PassportWizard product={product} cancel={vi.fn()} /></MemoryRouter></QueryClientProvider>);
    const user = userEvent.setup();
    await user.selectOptions(await screen.findByLabelText('Passport schema'), 'schema');
    await user.selectOptions(await screen.findByLabelText('Schema version'), 'version');
    await user.click(screen.getByRole('button', { name: 'Continue' }));
    await user.click(screen.getByRole('button', { name: 'Continue' }));
    await user.type(await screen.findByLabelText('chemistry (required)'), 'LFP');
    expect(create).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Continue' }));
    expect((screen.getByRole('button', { name: 'Create draft' }) as HTMLButtonElement).disabled).toBe(true);
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Create draft' }));
    expect(create).toHaveBeenCalledWith('org', 'product', { title: 'Battery', schemaVersionId: 'version', data: { chemistry: 'LFP' } }, expect.any(AbortSignal));
  });
});
