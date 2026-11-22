import { apiClient, ApiError } from '../shared/api/apiClient';
import { aiRequestSchema, aiResponseSchema, csvHeaderSchema, csvReadSchema, importJobSchema } from './bulkImportTypes';
import type { AiMappingRequest } from './bulkImportTypes';

const scoped = (path: string, organizationId: string) => `${path}?${new URLSearchParams({ organizationId })}`;
function fileBody(file: File) { const body = new FormData(); body.append('file', file, file.name); return body; }
export const bulkImportApi = {
  headers: async (org: string, file: File, signal?: AbortSignal) => csvHeaderSchema.parse(await apiClient.post(scoped('/api/bulk-imports/headers', org), fileBody(file), { signal })),
  preview: async (org: string, file: File, signal?: AbortSignal) => csvReadSchema.parse(await apiClient.post(scoped('/api/bulk-imports/preview', org), fileBody(file), { signal })),
  suggest: async (request: AiMappingRequest, signal?: AbortSignal) => aiResponseSchema.parse(await apiClient.post('/api/bulk-imports/mapping/suggest', aiRequestSchema.parse(request), { signal })),
  submit: async (org: string, categoryId: string, schemaVersionId: string, file: File, mapping: Record<string, string>, signal?: AbortSignal) => {
    const body = fileBody(file);
    body.append('mapping', new Blob([JSON.stringify(mapping)], { type: 'application/json' }), 'mapping.json');
    return importJobSchema.parse(await apiClient.post(`/api/bulk-imports?${new URLSearchParams({ organizationId: org, categoryId, schemaVersionId })}`, body, { signal }));
  },
  job: async (org: string, jobId: string, signal?: AbortSignal) => {
    const result = importJobSchema.parse(await apiClient.get(scoped(`/api/bulk-imports/jobs/${encodeURIComponent(jobId)}`, org), { signal }));
    if (result.id !== jobId) throw new ApiError(404, 'JOB_MISMATCH', 'The server returned a different import job.');
    return result;
  },
};
