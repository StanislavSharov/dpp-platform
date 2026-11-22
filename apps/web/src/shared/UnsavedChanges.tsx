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
  const dirty = useRef(false);
  const router = useContext(UNSAFE_DataRouterContext);
  const guard = useMemo<UnsavedGuard>(() => ({ setDirty: value => { dirty.current = value; }, markSaved: () => { dirty.current = false; }, confirmLeave: () => {
    if (!dirty.current) return true;
    if (!window.confirm(discardMessage)) return false;
    dirty.current = false; return true;
  } }), []);
  useEffect(() => {
    const beforeUnload = (event: BeforeUnloadEvent) => { if (dirty.current) { event.preventDefault(); event.returnValue = ''; } };
    window.addEventListener('beforeunload', beforeUnload);
    return () => window.removeEventListener('beforeunload', beforeUnload);
  }, []);
  return <UnsavedContext.Provider value={guard}>{router && <NavigationGuard guard={guard} />}{children}</UnsavedContext.Provider>;
}
