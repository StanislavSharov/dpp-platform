import { useEffect, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { OrganizationContext } from './OrganizationContext';
import { organizationApi, organizationKeys } from './organizationApi';
import { AccessContext, accessKey, accessSchema } from '../access/access';
import { apiClient } from '../shared/api/apiClient';

export function OrganizationProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [selection, setSelection] = useState<{ userId: string; id: string } | null>(null);
  const userId = user?.id ?? '';
  const [blocked, setBlocked] = useState(false);
  const refreshing = useRef(false);
  const access = useQuery({
    queryKey: [...accessKey(userId), selection?.id ?? 'initial'],
    queryFn: async ({ signal }) => accessSchema.parse(await apiClient.get('/api/me/access-context', { signal })),
    enabled: !!userId, staleTime: 0, refetchInterval: 30000, retry: false,
  });
  useEffect(() => {
    const refresh = () => {
      if (refreshing.current) return;
      refreshing.current = true;
      setBlocked(true);
      const scope = ['user', userId, 'organization'];
      void queryClient.cancelQueries({ queryKey: scope });
      queryClient.removeQueries({ queryKey: scope });
      void Promise.all([
        queryClient.invalidateQueries({ queryKey: accessKey(userId) }),
        queryClient.invalidateQueries({ queryKey: organizationKeys.list(userId) }),
      ]).finally(() => { refreshing.current = false; setBlocked(false); });
    };
    window.addEventListener('access-invalidated', refresh);
    return () => window.removeEventListener('access-invalidated', refresh);
  }, [queryClient, userId]);
  const query = useQuery({
    queryKey: organizationKeys.list(userId),
    queryFn: ({ signal }) => organizationApi.list(signal),
    enabled: !!userId,
  });
  const organizations = (query.data ?? []).filter(org => access.data?.memberships.some(m => m.organizationId === org.id));
  // Do not expose a previous user's selection or a revoked membership.
  const activeOrganization = query.isError || access.isError || blocked ? null :
    organizations.find(org => selection?.userId === userId && org.id === selection.id) ?? organizations[0] ?? null;
  function selectOrganization(id: string) {
    if (!organizations.some(org => org.id === id)) return;
    if (activeOrganization?.id === id) return;
    // Organization-scoped data must always use organizationKeys.scope().
    const scope = ['user', userId, 'organization'];
    void queryClient.cancelQueries({ queryKey: scope });
    queryClient.removeQueries({ queryKey: scope });
    queryClient.removeQueries({ queryKey: [...accessKey(userId), id], exact: true });
    setSelection({ userId, id });
  }
  return <AccessContext.Provider value={{ data: access.data, pending: access.isPending || blocked, error: access.error,
    refresh: () => window.dispatchEvent(new Event('access-invalidated')) }}><OrganizationContext.Provider value={{
    organizations, activeOrganization, selectOrganization,
    isPending: query.isPending, isFetching: query.isFetching, error: query.error,
    reload: () => { void query.refetch(); },
  }}>{children}</OrganizationContext.Provider></AccessContext.Provider>;
}
