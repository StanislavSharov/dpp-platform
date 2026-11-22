import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../src/shared/api/apiClient';
import { catalogApi } from '../src/catalog/catalogApi';
import { batterySchema, parseBatteryJson, positiveDecimal, productCreateSchema, batchFormSchema, itemFormSchema } from '../src/catalog/catalogTypes';

const org = 'org-123';
const product = 'product-456';
const batch = 'batch-789';
const timestamps = { createdAt: '2026-11-22T00:00:00Z', updatedAt: '2026-11-22T00:00:00Z', version: 0 };
const sampleProduct = { id: product, organizationId: org, categoryId: 'category-1', identifier: 'SKU-1', name: 'Cell', description: null, ...timestamps };
function response(data: unknown) { return new Response(JSON.stringify(data), { status: 200 }); }
afterEach(() => vi.unstubAllGlobals());

describe('Product catalog contracts', () => {
  it.each([
    ['product detail', () => catalogApi.product(org, product), { ...sampleProduct, organizationId: 'other' }],
    ['batch list', () => catalogApi.batches(org, product), [{ id: batch, productId: 'other', batchNumber: 'B', manufacturedAt: null, ...timestamps }]],
    ['batch detail', () => catalogApi.batch(org, product, batch), { id: batch, productId: 'other', batchNumber: 'B', manufacturedAt: null, ...timestamps }],
    ['item detail', () => catalogApi.item(org, batch, 'item'), { id: 'item', productId: product, batchId: 'other', serialNumber: 'S', ...timestamps }],
    ['battery list', () => catalogApi.batteryData(org, product), [{ id: 'battery', productId: 'other', chemistry: 'LFP', nominalVoltage: 3.6, capacityAh: 1, energyWh: 3.6, ...timestamps }]],
  ] as const)('rejects a mismatched parent in %s', async (_name, request, dto) => {
    vi.stubGlobal('fetch', vi.fn(async () => response(dto)));
    await expect(request()).rejects.toMatchObject({ status: 404, code: 'PARENT_MISMATCH' });
  });

  it('matches Spring DTO length and calendar constraints', () => {
    const values = { name: 'Cell', identifier: 'SKU', categoryId: 'category', description: '' };
    expect(productCreateSchema.safeParse({ ...values, name: 'x'.repeat(255), identifier: 'x'.repeat(100) }).success).toBe(true);
    expect(productCreateSchema.safeParse({ ...values, name: 'x'.repeat(256) }).success).toBe(false);
    expect(productCreateSchema.safeParse({ ...values, identifier: 'x'.repeat(101) }).success).toBe(false);
    for (const manufacturedAt of ['', '2024-02-29']) expect(batchFormSchema.safeParse({ batchNumber: 'B', manufacturedAt }).success).toBe(true);
    for (const manufacturedAt of ['2026-02-29', '2026-13-01']) expect(batchFormSchema.safeParse({ batchNumber: 'B', manufacturedAt }).success).toBe(false);
    expect(itemFormSchema.safeParse({ serialNumber: ' '.repeat(10) }).success).toBe(false);
    expect(itemFormSchema.safeParse({ serialNumber: 'x'.repeat(256) }).success).toBe(false);
  });

  it.each(['battery', 'batch', 'item'] as const)('scopes %s updates and deletes to the organization', async entity => {
    const fetchMock = vi.fn(async (_url: string, init: RequestInit) => {
      if (init.method === 'DELETE') return new Response(null, { status: 204 });
      return response(entity === 'battery' ? { id: 'id', productId: product, chemistry: 'LFP', nominalVoltage: 3.6, capacityAh: 1, energyWh: 3.6, ...timestamps }
        : entity === 'batch' ? { id: 'id', productId: product, batchNumber: 'B', manufacturedAt: null, ...timestamps }
        : { id: 'id', productId: product, batchId: batch, serialNumber: 'S', ...timestamps });
    });
    vi.stubGlobal('fetch', fetchMock);
    if (entity === 'battery') { await catalogApi.updateBattery(org, 'id', { chemistry: 'LFP', nominalVoltage: '3.6', capacityAh: '1', energyWh: '3.6' }); await catalogApi.deleteBattery(org, 'id'); }
    if (entity === 'batch') { await catalogApi.updateBatch(org, 'id', { batchNumber: 'B', manufacturedAt: '' }); await catalogApi.deleteBatch(org, 'id'); }
    if (entity === 'item') { await catalogApi.updateItem(org, 'id', { serialNumber: 'S' }); await catalogApi.deleteItem(org, 'id'); }
    for (const [url] of fetchMock.mock.calls) expect(url).toContain('/id?organizationId=org-123');
    expect(fetchMock.mock.calls.map(([, init]) => init.method)).toEqual(['PUT', 'DELETE']);
  });
  it('passes the active organization in list/detail/update/delete requests', async () => {
    const calls: Array<{ url: string; method: string; body?: string }> = [];
    vi.stubGlobal('fetch', vi.fn(async (url: string, init: RequestInit) => {
      calls.push({ url, method: init.method ?? 'GET', body: typeof init.body === 'string' ? init.body : undefined });
      if (init.method === 'DELETE') return new Response(null, { status: 204 });
      return response(url.includes('/products?') ? [sampleProduct] : init.method === 'PUT' ? { ...sampleProduct, name: 'Updated' } : sampleProduct);
    }));
    await catalogApi.products(org);
    await catalogApi.product(org, product);
    await catalogApi.updateProduct(org, product, { name: 'Updated', description: '' });
    await catalogApi.deleteProduct(org, product);
    expect(calls.map(call => call.url)).toEqual([
      '/api/products?organizationId=org-123',
      '/api/products/product-456?organizationId=org-123',
      '/api/products/product-456?organizationId=org-123',
      '/api/products/product-456?organizationId=org-123',
    ]);
    expect(JSON.parse(calls[2].body ?? '{}')).toEqual({ name: 'Updated', description: '' });
  });

  it('posts creation with active organization and translates empty manufactured date to null', async () => {
    const requests: RequestInit[] = [];
    vi.stubGlobal('fetch', vi.fn(async (url: string, init: RequestInit) => {
      requests.push(init);
      return response(url === '/api/product-batches'
        ? { id: batch, productId: product, batchNumber: 'B-1', manufacturedAt: null, ...timestamps }
        : sampleProduct);
    }));
    await catalogApi.createProduct(org, { name: 'Cell', identifier: 'SKU-1', categoryId: 'category-1', description: '' });
    await catalogApi.createBatch(org, product, { batchNumber: 'B-1', manufacturedAt: '' });
    expect(JSON.parse(String(requests[0].body))).toMatchObject({ organizationId: org, identifier: 'SKU-1', categoryId: 'category-1' });
    expect(JSON.parse(String(requests[1].body))).toEqual({ organizationId: org, productId: product, batchNumber: 'B-1', manufacturedAt: null });
  });

  it('rejects records returned outside the selected organization or parent', async () => {
    vi.stubGlobal('fetch', vi.fn(async (url: string) => response(url.startsWith('/api/products?')
      ? [{ ...sampleProduct, organizationId: 'other-org' }]
      : [{ id: 'item', productId: product, batchId: 'other-batch', serialNumber: 'serial', ...timestamps }])));
    await expect(catalogApi.products(org)).rejects.toMatchObject({ code: 'PARENT_MISMATCH', status: 404 });
    await expect(catalogApi.items(org, batch)).rejects.toMatchObject({ code: 'PARENT_MISMATCH', status: 404 });
  });

  it('preserves BigDecimal fields exactly while parsing battery DTO JSON', () => {
    const json = '{"id":"battery","productId":"product-456","chemistry":"LFP 21700","nominalVoltage":3.600001,"capacityAh":9999999999999.999999,"energyWh":42.00,"createdAt":"2026-11-22T00:00:00Z","updatedAt":"2026-11-22T00:00:00Z","version":0}';
    const data = batterySchema.parse(parseBatteryJson(json));
    expect(data.chemistry).toBe('LFP 21700');
    expect(data.nominalVoltage).toBe('3.600001');
    expect(data.capacityAh).toBe('9999999999999.999999');
    expect(data.energyWh).toBe('42.00');
  });

  it('accepts the backend decimal precision and rejects zero, exponent, and excess precision', () => {
    for (const valid of ['0.000001', '9999999999999.999999', '42.00']) expect(positiveDecimal.safeParse(valid).success).toBe(true);
    for (const invalid of ['0', '0.0000001', '10000000000000', '1e3', '-1', '.5']) expect(positiveDecimal.safeParse(invalid).success).toBe(false);
  });

  it('retains backend authorization failures as API errors', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ code: 'ACCESS_DENIED', message: 'Forbidden' }), { status: 403 })));
    await expect(catalogApi.products(org)).rejects.toMatchObject({ status: 403, code: 'ACCESS_DENIED' });
    await expect(catalogApi.deleteProduct(org, product)).rejects.toBeInstanceOf(ApiError);
  });
});

