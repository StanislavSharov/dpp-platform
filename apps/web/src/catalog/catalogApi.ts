import { z } from 'zod';
import { apiClient, ApiError } from '../shared/api/apiClient';
import type { ApiOptions } from '../shared/api/apiClient';
import { productSchema, categorySchema, batterySchema, batchSchema, itemSchema, parseBatteryJson } from './catalogTypes';
import type { ProductCreate, ProductEdit, BatteryEdit, BatchEdit, ItemEdit } from './catalogTypes';

const idPath = (base: string, id: string) => `${base}/${encodeURIComponent(id)}`;
const scoped = (base: string, organizationId: string, parent?: { productId: string } | { batchId: string }) => `${base}?${new URLSearchParams({ organizationId, ...parent })}`;
const products = '/api/products';
const batteries = '/api/battery-product-data';
const batches = '/api/product-batches';
const items = '/api/product-items';
const options = (signal?: AbortSignal) => ({ signal });
const batteryOptions = (signal?: AbortSignal): ApiOptions => ({ signal, parseResponse: parseBatteryJson });
function assertParent(actual: string, expected: string) {
  if (actual !== expected) throw new ApiError(404, 'PARENT_MISMATCH', 'This record does not belong to the selected workspace or parent.');
}

export const catalogApi = {
  categories: async (signal?: AbortSignal) => z.array(categorySchema).parse(await apiClient.get('/api/productscategory', options(signal))),
  products: async (org: string, signal?: AbortSignal) => {
    const result = z.array(productSchema).parse(await apiClient.get(scoped(products, org), options(signal)));
    result.forEach(product => assertParent(product.organizationId, org));
    return result;
  },
  product: async (org: string, id: string, signal?: AbortSignal) => {
    const result = productSchema.parse(await apiClient.get(scoped(idPath(products, id), org), options(signal)));
    assertParent(result.organizationId, org);
    return result;
  },
  createProduct: async (org: string, values: ProductCreate, signal?: AbortSignal) => productSchema.parse(await apiClient.post(products, { ...values, organizationId: org }, options(signal))),
  updateProduct: async (org: string, id: string, values: ProductEdit, signal?: AbortSignal) => productSchema.parse(await apiClient.put(scoped(idPath(products, id), org), { name: values.name, description: values.description }, options(signal))),
  deleteProduct: (org: string, id: string, signal?: AbortSignal) => apiClient.delete(scoped(idPath(products, id), org), options(signal)),
  batteryData: async (org: string, productId: string, signal?: AbortSignal) => {
    const result = z.array(batterySchema).parse(await apiClient.get(scoped(batteries, org, { productId }), batteryOptions(signal)));
    result.forEach(data => assertParent(data.productId, productId));
    return result;
  },
  createBattery: async (org: string, productId: string, values: BatteryEdit, signal?: AbortSignal) => batterySchema.parse(await apiClient.post(batteries, { ...values, organizationId: org, productId }, batteryOptions(signal))),
  updateBattery: async (org: string, id: string, values: BatteryEdit, signal?: AbortSignal) => batterySchema.parse(await apiClient.put(scoped(idPath(batteries, id), org), values, batteryOptions(signal))),
  deleteBattery: (org: string, id: string, signal?: AbortSignal) => apiClient.delete(scoped(idPath(batteries, id), org), options(signal)),
  batches: async (org: string, productId: string, signal?: AbortSignal) => {
    const result = z.array(batchSchema).parse(await apiClient.get(scoped(batches, org, { productId }), options(signal)));
    result.forEach(batch => assertParent(batch.productId, productId));
    return result;
  },
  batch: async (org: string, productId: string, id: string, signal?: AbortSignal) => {
    const result = batchSchema.parse(await apiClient.get(scoped(idPath(batches, id), org), options(signal)));
    assertParent(result.productId, productId);
    return result;
  },
  createBatch: async (org: string, productId: string, values: BatchEdit, signal?: AbortSignal) => batchSchema.parse(await apiClient.post(batches, { ...values, manufacturedAt: values.manufacturedAt || null, organizationId: org, productId }, options(signal))),
  updateBatch: async (org: string, id: string, values: BatchEdit, signal?: AbortSignal) => batchSchema.parse(await apiClient.put(scoped(idPath(batches, id), org), { ...values, manufacturedAt: values.manufacturedAt || null }, options(signal))),
  deleteBatch: (org: string, id: string, signal?: AbortSignal) => apiClient.delete(scoped(idPath(batches, id), org), options(signal)),
  items: async (org: string, batchId: string, signal?: AbortSignal) => {
    const result = z.array(itemSchema).parse(await apiClient.get(scoped(items, org, { batchId }), options(signal)));
    result.forEach(item => assertParent(item.batchId, batchId));
    return result;
  },
  item: async (org: string, batchId: string, id: string, signal?: AbortSignal) => {
    const result = itemSchema.parse(await apiClient.get(scoped(idPath(items, id), org), options(signal)));
    assertParent(result.batchId, batchId);
    return result;
  },
  createItem: async (org: string, batchId: string, values: ItemEdit, signal?: AbortSignal) => itemSchema.parse(await apiClient.post(items, { ...values, organizationId: org, batchId }, options(signal))),
  updateItem: async (org: string, id: string, values: ItemEdit, signal?: AbortSignal) => itemSchema.parse(await apiClient.put(scoped(idPath(items, id), org), values, options(signal))),
  deleteItem: (org: string, id: string, signal?: AbortSignal) => apiClient.delete(scoped(idPath(items, id), org), options(signal)),
};
