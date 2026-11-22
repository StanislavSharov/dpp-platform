import { useEffect, useSyncExternalStore } from 'react';
import type { ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { AuthContext } from './AuthContext';
import { AuthSession, authSession } from './authSession';

export function AuthProvider({ children, session = authSession }: { children: ReactNode; session?: AuthSession }) {
  const queryClient = useQueryClient();
  const auth = useSyncExternalStore(session.subscribe, session.getSnapshot);
  useEffect(() => {
    let userId = session.getSnapshot().user?.id;
    const unsubscribe = session.subscribe(() => {
      const nextId = session.getSnapshot().user?.id;
      if (nextId !== userId) {
        // Clear both query and mutation caches before the next identity renders.
        void queryClient.cancelQueries();
        queryClient.clear();
        userId = nextId;
      }
    });
    // Public passport visits must not initiate refresh or require an account.
    if (!window.location.pathname.startsWith('/p/')) void session.restore();
    return unsubscribe;
  }, [queryClient, session]);
  return <AuthContext.Provider value={{
    ...auth, isAuthenticated: auth.status === 'authenticated',
    login: session.login, logout: session.logout, restore: session.restore,
    dismissRestoreError: session.dismissRestoreError,
  }}>{children}</AuthContext.Provider>;
}
