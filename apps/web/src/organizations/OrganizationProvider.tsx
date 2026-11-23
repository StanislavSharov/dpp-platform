import { useEffect, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { OrganizationContext } from './OrganizationContext';
import { organizationApi, organizationKeys } from './organizationApi';
import { AccessContext, accessKey, accessSchema } from '../access/access';
import { useConfirmLeave, useHasUnsavedChanges } from '../shared/unsavedChangesContext';
import { apiClient } from '../shared/api/apiClient';

export function OrganizationProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [selection, setSelection] = useState<{ userId: string; id: string } | null>(null);
  const userId = user?.id ?? '';
  const dirty = useHasUnsavedChanges();
  const confirmLeave = useConfirmLeave();
  const [refreshRequested, setRefreshRequested] = useState(0);
  const refreshed = useRef(0);
  const access = useQuery({
    queryKey: [...accessKey(userId), selection?.id ?? 'initial'],
    queryFn: async ({ signal }) => accessSchema.parse(await apiClient.get('/api/me/access-context', { signal })),
    enabled: !!userId, staleTime: 0, refetchInterval: 30000, retry: false,
  });
  useEffect(() => {
    const refresh = () => setRefreshRequested(value => value + 1);
    window.addEventListener('access-invalidated', refresh);
    return () => window.removeEventListener('access-invalidated', refresh);
  }, []);
  useEffect(() => {
    if (refreshed.current === refreshRequested || dirty) return;
    refreshed.current = refreshRequested;
    // Retain cached data during refresh so mounted editors are not replaced by loading UI.
    void queryClient.invalidateQueries({ queryKey: ['user', userId, 'organization'] });
    void queryClient.invalidateQueries({ queryKey: accessKey(userId) });
    void queryClient.invalidateQueries({ queryKey: organizationKeys.list(userId) });
  }, [refreshRequested, dirty, queryClient, userId]);
  const query = useQuery({
    queryKey: organizationKeys.list(userId),
    queryFn: ({ signal }) => organizationApi.list(signal),
    enabled: !!userId,
  });
  // Keep the rendered access/organization snapshot while any editor owns unsaved input.
  // Queries still refresh normally; their latest results are applied once editors are clean.
  const [snapshot, setSnapshot] = useState({ access: access.data, accessError: access.error, organizations: query.data, organizationError: query.error });
  const changed = snapshot.access !== access.data || snapshot.accessError !== access.error || snapshot.organizations !== query.data || snapshot.organizationError !== query.error;
  if (!dirty && changed) setSnapshot({ access: access.data, accessError: access.error, organizations: query.data, organizationError: query.error });
  const organizations = (snapshot.organizations ?? []).filter(org => snapshot.access?.memberships.some(m => m.organizationId === org.id));
  const activeOrganization = snapshot.organizationError || snapshot.accessError ? null :
    organizations.find(org => selection?.userId === userId && org.id === selection.id) ?? organizations[0] ?? null;
  function selectOrganization(id: string) {
    if (!organizations.some(org => org.id === id)) return false;
    if (activeOrganization?.id === id) return false;
    if (!confirmLeave()) return false;
    // Organization-scoped data must always use organizationKeys.scope().
    const scope = ['user', userId, 'organization'];
    void queryClient.cancelQueries({ queryKey: scope });
    queryClient.removeQueries({ queryKey: scope });
    queryClient.removeQueries({ queryKey: [...accessKey(userId), id], exact: true });
    setSelection({ userId, id });
    return true;
  }
  return <AccessContext.Provider value={{ data: snapshot.access, pending: !snapshot.access && access.isPending, error: snapshot.accessError,
    refresh: () => window.dispatchEvent(new Event('access-invalidated')) }}><OrganizationContext.Provider value={{
    organizations, activeOrganization, selectOrganization,
    isPending: !snapshot.organizations && query.isPending, isFetching: query.isFetching, error: snapshot.organizationError,
    reload: () => { void query.refetch(); },
  }}>{children}</OrganizationContext.Provider></AccessContext.Provider>;
}
