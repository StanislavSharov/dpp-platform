import { useEffect, useSyncExternalStore } from 'react';
import type { ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { AuthContext } from './AuthContext';
import { authSession } from './authSession';

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const auth = useSyncExternalStore(authSession.subscribe, authSession.getSnapshot);
  useEffect(() => {
    let userId = authSession.getSnapshot().user?.id;
    const unsubscribe = authSession.subscribe(() => {
      const nextId = authSession.getSnapshot().user?.id;
      if (nextId !== userId) {
        // Clear both query and mutation caches before the next identity renders.
        void queryClient.cancelQueries();
        queryClient.clear();
        userId = nextId;
      }
    });
    void authSession.restore();
    return unsubscribe;
  }, [queryClient]);
  return <AuthContext.Provider value={{
    ...auth, isAuthenticated: auth.status === 'authenticated',
    login: authSession.login, logout: authSession.logout, restore: authSession.restore,
  }}>{children}</AuthContext.Provider>;
}
