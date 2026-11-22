import { useQuery } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { organizationKeys } from '../organizations/organizationApi';
import { useScopedMutation } from '../shared/useScopedMutation';
import { bulkImportApi } from './bulkImportApi';

export function useBulkScope() {
  const { user } = useAuth(); const { activeOrganization } = useOrganization();
  if (!user || !activeOrganization) throw new Error('Bulk import requires an active organization.');
  return { userId: user.id, organizationId: activeOrganization.id, key: [...organizationKeys.scope(user.id, activeOrganization.id), 'bulk-import'] as const };
}
export function useBulkMutation<T, V>(operation: (values: V, signal: AbortSignal) => Promise<T>, done?: (result: T) => void) {
  const { key } = useBulkScope(); return useScopedMutation([...key, 'actions'], operation, done);
}
export function useCsvPreview(file: File, selectionId: string) {
  const { key, organizationId } = useBulkScope();
  const headers = useQuery({ queryKey: [...key, 'headers', selectionId], queryFn: ({ signal }) => bulkImportApi.headers(organizationId, file, signal), gcTime: 0, staleTime: Infinity, refetchOnWindowFocus: false });
  const preview = useQuery({ queryKey: [...key, 'preview', selectionId], queryFn: ({ signal }) => bulkImportApi.preview(organizationId, file, signal), gcTime: 0, staleTime: Infinity, refetchOnWindowFocus: false });
  return { headers, preview };
}
export function useImportJob(jobId: string) {
  const { key, organizationId } = useBulkScope();
  return useQuery({ queryKey: [...key, 'job', jobId], queryFn: ({ signal }) => bulkImportApi.job(organizationId, jobId, signal), staleTime: 0, retry: false,
    refetchInterval: query => !query.state.error && ['QUEUED', 'RUNNING'].includes(query.state.data?.status ?? '') ? 3000 : false,
    refetchIntervalInBackground: false,
  });
}
