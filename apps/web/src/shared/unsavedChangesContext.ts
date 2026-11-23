import { createContext, useContext, useLayoutEffect, useState, useSyncExternalStore } from 'react';

export const discardMessage = 'You have unsaved workspace changes. Discard them and leave?';
export type UnsavedGuard = {
  setDirty: (id: symbol, value: boolean) => void;
  confirmLeave: () => boolean;
  isDirty: (id: symbol) => boolean;
  subscribe: (listener: () => void) => () => void;
  getSnapshot: () => boolean;
};
export const UnsavedContext = createContext<UnsavedGuard | null>(null);
export function useUnsavedChanges(dirty: boolean, owner?: symbol) {
  const guard = useContext(UnsavedContext);
  const [localId] = useState(() => Symbol('form'));
  const id = owner ?? localId;
  useLayoutEffect(() => {
    guard?.setDirty(id, dirty);
  }, [guard, id, dirty]);
  useLayoutEffect(() => () => guard?.setDirty(id, false), [guard, id]);
  return {
    confirmDiscard: () => {
      if ((guard ? guard.isDirty(id) : dirty) && !window.confirm(discardMessage)) return false;
      guard?.setDirty(id, false);
      return true;
    },
    markSaved: () => guard?.setDirty(id, false),
  };
}
export function useConfirmLeave() { return useContext(UnsavedContext)?.confirmLeave ?? (() => true); }
export function useClearUnsavedChanges(id: symbol) {
  const guard = useContext(UnsavedContext);
  return () => guard?.setDirty(id, false);
}
const subscribeEmpty = () => () => undefined;
const clean = () => false;
export function useHasUnsavedChanges() {
  const guard = useContext(UnsavedContext);
  return useSyncExternalStore(guard?.subscribe ?? subscribeEmpty, guard?.getSnapshot ?? clean, clean);
}
