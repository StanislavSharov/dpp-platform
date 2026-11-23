import { useContext, useEffect, useMemo, useRef } from 'react';
import type { ReactNode } from 'react';
import { UNSAFE_DataRouterContext, useBlocker } from 'react-router';

import { discardMessage, UnsavedContext } from './unsavedChangesContext';
import type { UnsavedGuard } from './unsavedChangesContext';
function NavigationGuard({ guard }: { guard: UnsavedGuard }) {
  const blocker = useBlocker(() => !guard.confirmLeave());
  useEffect(() => { if (blocker.state === 'blocked') blocker.reset(); }, [blocker]);
  return null;
}
export function UnsavedChangesProvider({ children }: { children: ReactNode }) {
  const dirty = useRef(new Set<symbol>());
  const listeners = useRef(new Set<() => void>());
  const router = useContext(UNSAFE_DataRouterContext);
  const guard = useMemo<UnsavedGuard>(() => ({
    setDirty: (id, value) => {
      const wasDirty = dirty.current.size > 0;
      if (value) dirty.current.add(id); else dirty.current.delete(id);
      if (wasDirty !== (dirty.current.size > 0)) listeners.current.forEach(listener => listener());
    },
    isDirty: id => dirty.current.has(id),
    subscribe: listener => { listeners.current.add(listener); return () => { listeners.current.delete(listener); }; },
    getSnapshot: () => dirty.current.size > 0,
    // Confirmation never clears registrations: only their owners can do that.
    confirmLeave: () => !dirty.current.size || window.confirm(discardMessage),
  }), []);
  useEffect(() => {
    const beforeUnload = (event: BeforeUnloadEvent) => { if (dirty.current.size) { event.preventDefault(); event.returnValue = ''; } };
    window.addEventListener('beforeunload', beforeUnload);
    return () => window.removeEventListener('beforeunload', beforeUnload);
  }, []);
  return <UnsavedContext.Provider value={guard}>{router && <NavigationGuard guard={guard} />}{children}</UnsavedContext.Provider>;
}
