import { useQuery } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { organizationKeys } from '../organizations/organizationApi';
import { useOrganization } from '../organizations/useOrganization';
import { useScopedMutation } from '../shared/useScopedMutation';
import { passportApi } from './passportApi';

export const passportKeys = { scope: (user: string, org: string) => [...organizationKeys.scope(user, org), 'passports'] as const };
export function usePassportScope() {
  const { user } = useAuth(); const { activeOrganization } = useOrganization();
  if (!user || !activeOrganization) throw new Error('Passports require an active workspace.');
  return { organizationId: activeOrganization.id, key: passportKeys.scope(user.id, activeOrganization.id) };
}
export function usePassports() {
  const { organizationId, key } = usePassportScope();
  return useQuery({ queryKey: [...key, 'list'], queryFn: ({ signal }) => passportApi.list(organizationId, signal) });
}
export function usePassport(id: string) {
  const { organizationId, key } = usePassportScope();
  return useQuery({ queryKey: [...key, 'detail', id], queryFn: ({ signal }) => passportApi.get(organizationId, id, signal) });
}
export function useDrafts(id: string) {
  const { organizationId, key } = usePassportScope();
  return useQuery({ queryKey: [...key, 'detail', id, 'drafts'], queryFn: ({ signal }) => passportApi.drafts(organizationId, id, signal) });
}
export function useDraft(passport: string, draft: string) {
  const { organizationId, key } = usePassportScope();
  return useQuery({ queryKey: [...key, 'detail', passport, 'draft', draft], queryFn: ({ signal }) => passportApi.draft(organizationId, passport, draft, signal) });
}
export function usePassportMutation<T, V>(operation: (values: V, signal: AbortSignal) => Promise<T>, done?: (value: T) => void) {
  const { key } = usePassportScope();
  return useScopedMutation(key, operation, done);
}
