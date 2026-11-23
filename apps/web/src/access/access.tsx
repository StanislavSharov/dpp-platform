import { createContext, useContext } from 'react';
import { z } from 'zod';
import { useOrganization } from '../organizations/useOrganization';

export const roleSchema = z.enum(['OWNER', 'ADMIN', 'EDITOR', 'VIEWER']);
export type Role = z.infer<typeof roleSchema>;
export const accessSchema = z.object({
  user: z.object({ id: z.string(), email: z.string(), firstName: z.string().nullable(), lastName: z.string().nullable() }),
  systemAdmin: z.boolean(),
  memberships: z.array(z.object({ organizationId: z.string(), role: roleSchema, version: z.number() })),
});
export type Access = z.infer<typeof accessSchema>;
export const AccessContext = createContext<{ data?: Access; pending: boolean; error: unknown; refresh: () => void }>({ pending: true, error: null, refresh: () => undefined });
export const accessKey = (userId: string) => ['user', userId, 'access'] as const;
export function permissions(role?: Role) {
  return { role, canEdit: role === 'OWNER' || role === 'ADMIN' || role === 'EDITOR', canManage: role === 'OWNER' || role === 'ADMIN', isOwner: role === 'OWNER', canRead: !!role };
}
export function useAccess() { return useContext(AccessContext); }
export function usePermissions() {
  const access = useAccess();
  const { activeOrganization } = useOrganization();
  return permissions(!access.pending && !access.error ? access.data?.memberships.find(m => m.organizationId === activeOrganization?.id)?.role : undefined);
}
