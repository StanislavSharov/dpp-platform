import { useState } from 'react';
import type { ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { OrganizationContext } from './OrganizationContext';
import { organizationApi, organizationKeys } from './organizationApi';

export function OrganizationProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [selection, setSelection] = useState<{ userId: string; id: string } | null>(null);
  const userId = user?.id ?? '';
  const query = useQuery({
    queryKey: organizationKeys.list(userId),
    queryFn: ({ signal }) => organizationApi.list(signal),
    enabled: !!userId,
  });
  const organizations = query.data ?? [];
  // Do not expose a previous user's selection or a revoked membership.
  const activeOrganization = query.isError ? null :
    organizations.find(org => selection?.userId === userId && org.id === selection.id) ?? organizations[0] ?? null;
  function selectOrganization(id: string) {
    if (!organizations.some(org => org.id === id)) return;
    if (activeOrganization?.id === id) return;
    // Organization-scoped data must always use organizationKeys.scope().
    const scope = ['user', userId, 'organization'];
    void queryClient.cancelQueries({ queryKey: scope });
    queryClient.removeQueries({ queryKey: scope });
    setSelection({ userId, id });
  }
  return <OrganizationContext.Provider value={{
    organizations, activeOrganization, selectOrganization,
    isPending: query.isPending, isFetching: query.isFetching, error: query.error,
    reload: () => { void query.refetch(); },
  }}>{children}</OrganizationContext.Provider>;
}
