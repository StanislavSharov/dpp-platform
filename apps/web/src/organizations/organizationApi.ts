import { z } from 'zod';
import { apiClient } from '../shared/api/apiClient';

export const organizationResponseSchema = z.object({
  id: z.string(), name: z.string(), slug: z.string(), createdAt: z.string(), updatedAt: z.string(),
});
export type Organization = z.infer<typeof organizationResponseSchema>;
export const organizationKeys = {
  list: (userId: string) => ['user', userId, 'organizations'] as const,
  scope: (userId: string, organizationId: string) => ['user', userId, 'organization', organizationId] as const,
};
export const organizationApi = {
  list: async (signal?: AbortSignal) => z.array(organizationResponseSchema).parse(await apiClient.get('/api/organizations', { signal })),
  create: async (values: { name: string; slug: string }) => organizationResponseSchema.parse(await apiClient.post('/api/organizations', values)),
};
