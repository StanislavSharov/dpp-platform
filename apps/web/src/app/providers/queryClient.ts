import { QueryClient } from '@tanstack/react-query';

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      // Explicit retries keep 401/403/429 and non-idempotent operations predictable.
      queries: { retry: false, staleTime: 30000 },
      mutations: { retry: false },
    },
  });
}
