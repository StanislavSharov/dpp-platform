import { z } from 'zod';
import { apiClient, ApiError } from '../shared/api/apiClient';
import { passportSchema, draftSchema, schemaSchema, schemaVersionSchema, createPassportSchema, createDraftSchema, updateDraftSchema } from './passportTypes';
import type { CreateDraft, UpdateDraft } from './passportTypes';
import { publicPassportSchema, validationResultSchema } from './passportTypes';
import { parseJson, stringifyJson } from '../shared/json';

const jsonOptions = (signal?: AbortSignal) => ({ signal, parseResponse: parseJson, serializeBody: stringifyJson });

const pathId = (id: string) => encodeURIComponent(id);
const scope = (path: string, organizationId: string) => `${path}?${new URLSearchParams({ organizationId })}`;
const passportPath = (id: string) => `/api/passports/${pathId(id)}`;
const draftsPath = (id: string) => `${passportPath(id)}/drafts`;
const draftPath = (passport: string, draft: string) => `${draftsPath(passport)}/${pathId(draft)}`;
function match(actual: string, expected: string) {
  if (actual !== expected) throw new ApiError(404, 'PARENT_MISMATCH', 'This record does not belong to the selected parent.');
}
export const passportApi = {
  createProductDraft: async (org: string, productId: string, values: CreateDraft, signal?: AbortSignal) =>
    draftSchema.parse(await apiClient.post(scope(`/api/products/${pathId(productId)}/passport-drafts`, org), createDraftSchema.parse(values), jsonOptions(signal))),
  public: async (id: string, signal?: AbortSignal) => {
    const value = publicPassportSchema.parse(await apiClient.get(`/api/public/passports/${pathId(id)}`, { ...jsonOptions(signal), auth: false, credentials: 'omit' }));
    match(value.id, id); return value;
  },
  qr: async (id: string, signal?: AbortSignal) => {
    const blob = await apiClient.get<Blob>(`${passportPath(id)}/qr`, { signal, responseType: 'blob' });
    if (blob.type.split(';')[0] !== 'image/png') throw new ApiError(502, 'INVALID_RESPONSE', 'The server did not return a PNG image.');
    return blob;
  },
  validate: async (org: string, passport: string, draft: string, expectedVersion: number, signal?: AbortSignal) => {
    const result = validationResultSchema.parse(await apiClient.post(`${scope(`${draftPath(passport, draft)}/validate`, org)}`, { expectedVersion }, jsonOptions(signal)));
    match(result.draftId, draft); return result;
  },
  publish: async (org: string, passport: string, draft: string, expectedVersion: number, signal?: AbortSignal) => {
    const result = passportSchema.parse(await apiClient.post(scope(`${draftPath(passport, draft)}/publish`, org), { expectedVersion }, jsonOptions(signal)));
    match(result.id, passport); return result;
  },
  list: async (org: string, signal?: AbortSignal) => z.array(passportSchema).parse(await apiClient.get(scope('/api/passports', org), jsonOptions(signal))),
  get: async (org: string, id: string, signal?: AbortSignal) => {
    const value = passportSchema.parse(await apiClient.get(scope(passportPath(id), org), jsonOptions(signal))); match(value.id, id); return value;
  },
  forProduct: async (org: string, productId: string, signal?: AbortSignal) => {
    const value = passportSchema.parse(await apiClient.get(scope(`/api/passports/product/${pathId(productId)}`, org), jsonOptions(signal))); match(value.productId, productId); return value;
  },
  create: async (org: string, productId: string, signal?: AbortSignal) => {
    const value = passportSchema.parse(await apiClient.post('/api/passports', createPassportSchema.parse({ organizationId: org, productId }), jsonOptions(signal))); match(value.productId, productId); return value;
  },
  delete: (org: string, id: string, signal?: AbortSignal) => apiClient.delete(scope(passportPath(id), org), jsonOptions(signal)),
  drafts: async (org: string, passportId: string, signal?: AbortSignal) => {
    const values = z.array(draftSchema).parse(await apiClient.get(scope(draftsPath(passportId), org), jsonOptions(signal))); values.forEach(value => match(value.passportId, passportId)); return values;
  },
  draft: async (org: string, passportId: string, id: string, signal?: AbortSignal) => {
    const value = draftSchema.parse(await apiClient.get(scope(draftPath(passportId, id), org), jsonOptions(signal))); match(value.passportId, passportId); match(value.id, id); return value;
  },
  createDraft: async (org: string, passportId: string, values: CreateDraft, signal?: AbortSignal) => {
    const value = draftSchema.parse(await apiClient.post(scope(draftsPath(passportId), org), createDraftSchema.parse(values), jsonOptions(signal))); match(value.passportId, passportId); return value;
  },
  updateDraft: async (org: string, passportId: string, id: string, values: UpdateDraft, signal?: AbortSignal) => {
    const value = draftSchema.parse(await apiClient.put(scope(draftPath(passportId, id), org), updateDraftSchema.parse(values), jsonOptions(signal))); match(value.passportId, passportId); match(value.id, id); return value;
  },
  deleteDraft: (org: string, passportId: string, id: string, signal?: AbortSignal) => apiClient.delete(scope(draftPath(passportId, id), org), jsonOptions(signal)),
  schemas: async (categoryId: string, signal?: AbortSignal) => {
    const values = z.array(schemaSchema).parse(await apiClient.get(`/api/passport-schemas/category/${pathId(categoryId)}`, jsonOptions(signal))); values.forEach(value => match(value.categoryId, categoryId)); return values;
  },
  schema: async (id: string, signal?: AbortSignal) => {
    const value = schemaSchema.parse(await apiClient.get(`/api/passport-schemas/${pathId(id)}`, jsonOptions(signal))); match(value.id, id); return value;
  },
  schemaVersions: async (schemaId: string, signal?: AbortSignal) => {
    const values = z.array(schemaVersionSchema).parse(await apiClient.get(`/api/passport-schema-versions?${new URLSearchParams({ schemaId })}`, jsonOptions(signal))); values.forEach(value => match(value.schemaId, schemaId)); return values;
  },
  schemaVersion: async (id: string, signal?: AbortSignal) => {
    const value = schemaVersionSchema.parse(await apiClient.get(`/api/passport-schema-versions/${pathId(id)}`, jsonOptions(signal))); match(value.id, id); return value;
  },
};
