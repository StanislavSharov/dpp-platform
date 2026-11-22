import { createContext, useContext, useLayoutEffect } from 'react';

export const discardMessage = 'You have unsaved workspace changes. Discard them and leave?';
export type UnsavedGuard = { setDirty: (value: boolean) => void; confirmLeave: () => boolean; markSaved: () => void };
export const UnsavedContext = createContext<UnsavedGuard | null>(null);
export function useUnsavedChanges(dirty: boolean) {
  const guard = useContext(UnsavedContext);
  useLayoutEffect(() => {
    guard?.setDirty(dirty);
    return () => guard?.setDirty(false);
  }, [guard, dirty]);
  return { confirmDiscard: () => guard?.confirmLeave() ?? (!dirty || window.confirm(discardMessage)), markSaved: () => guard?.markSaved() };
}
export function useConfirmLeave() { return useContext(UnsavedContext)?.confirmLeave ?? (() => true); }
export function useClearUnsavedChanges() { return useContext(UnsavedContext)?.markSaved ?? (() => undefined); }
