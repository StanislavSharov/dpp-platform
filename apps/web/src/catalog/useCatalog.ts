import { useEffect, useRef } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { organizationKeys } from '../organizations/organizationApi';

export function useCatalogScope() {
  const { user } = useAuth();
  const { activeOrganization } = useOrganization();
  if (!user || !activeOrganization) throw new Error('Catalog requires an active workspace.');
  return { organizationId: activeOrganization.id, key: [...organizationKeys.scope(user.id, activeOrganization.id), 'catalog'] as const };
}

export function useCatalogMutation<T, V>(operation: (values: V, signal: AbortSignal) => Promise<T>, onCommitted?: (result: T) => void) {
  const { key } = useCatalogScope();
  const client = useQueryClient();
  const active = useRef(true);
  const controllers = useRef(new Set<AbortController>());
  useEffect(() => {
    active.current = true;
    const pending = controllers.current;
    return () => { active.current = false; pending.forEach(controller => controller.abort()); };
  }, []);
  return useMutation({
    mutationKey: [...key, 'mutation'],
    mutationFn: async (values: V) => {
      const controller = new AbortController();
      controllers.current.add(controller);
      try {
        const result = await operation(values, controller.signal);
        if (!active.current || controller.signal.aborted) throw new DOMException('Workspace changed', 'AbortError');
        return result;
      } finally { controllers.current.delete(controller); }
    },
    onSuccess: result => {
      if (active.current) {
        onCommitted?.(result);
        return client.invalidateQueries({ queryKey: key });
      }
    },
  });
}
