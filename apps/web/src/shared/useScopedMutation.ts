import { useEffect, useRef } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { QueryKey } from '@tanstack/react-query';

/** Scope changes/unmounts abort work, including responses from transports ignoring abort. */
export function useScopedMutation<T, V>(key: QueryKey, operation: (values: V, signal: AbortSignal) => Promise<T>, onCommitted?: (result: T) => void) {
  const client = useQueryClient();
  const scope = JSON.stringify(key);
  const active = useRef<string | null>(scope);
  const controllers = useRef(new Set<AbortController>());
  useEffect(() => {
    active.current = scope;
    const pending = controllers.current;
    return () => { active.current = null; pending.forEach(controller => controller.abort()); };
  }, [scope]);
  return useMutation({
    mutationKey: [...key, 'mutation'],
    mutationFn: async (values: V) => {
      const controller = new AbortController(); controllers.current.add(controller);
      try {
        const result = await operation(values, controller.signal);
        if (active.current !== scope || controller.signal.aborted) throw new DOMException('Workspace changed', 'AbortError');
        return result;
      } finally { controllers.current.delete(controller); }
    },
    onSuccess: result => {
      if (active.current === scope) {
        onCommitted?.(result);
        return client.invalidateQueries({ queryKey: key });
      }
    },
  });
}
