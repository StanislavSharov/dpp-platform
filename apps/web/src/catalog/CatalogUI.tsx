import { useEffect, useId, useRef, useState } from 'react';
import type { ReactNode, InputHTMLAttributes } from 'react';
import type { UseFormRegisterReturn } from 'react-hook-form';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';
import { useCatalogScope } from './useCatalog';
import { useScopedMutation } from '../shared/useScopedMutation';
import type { QueryKey } from '@tanstack/react-query';

export function QueryMessage({ pending, error, retry, fetching = false }: { pending: boolean; error: unknown; retry: () => void; fetching?: boolean }) {
  const delay = useRetryDelay(error);
  if (pending) return <p role="status">Loading…</p>;
  if (!error) return null;
  return <div><ErrorNotice error={error} /><button className="secondary-button" onClick={retry} disabled={fetching || delay > 0}>{delay ? `Retry in ${delay}s` : 'Retry'}</button></div>;
}

export function Field({ label, registration, error, children, ...input }: {
  label: string; registration: UseFormRegisterReturn; error?: string; children?: ReactNode;
} & InputHTMLAttributes<HTMLInputElement>) {
  const id = useId();
  return <div className="form-field"><label htmlFor={id}>{label}</label>
    {children ?? <input {...input} {...registration} id={id} aria-invalid={!!error} aria-describedby={error ? `${id}-error` : undefined} />}
    {error && <p className="field-error" id={`${id}-error`}>{error}</p>}
  </div>;
}

export function SaveActions({ pending, error, cancel, label = 'Save changes', disabled = false }: { pending: boolean; error: unknown; cancel: () => void; label?: string; disabled?: boolean }) {
  const delay = useRetryDelay(error);
  return <><ErrorNotice error={error} /><div className="catalog-actions">
    <button className="primary-button" type="submit" disabled={pending || disabled || delay > 0}>{delay ? `Retry in ${delay}s` : pending ? 'Saving…' : label}</button>
    <button className="secondary-button" type="button" onClick={cancel} disabled={pending}>Cancel</button>
  </div></>;
}

export function Details({ entries }: { entries: [string, ReactNode][] }) {
  return <dl className="detail-list catalog-details">{entries.map(([name, value]) => <div key={name}><dt>{name}</dt><dd>{value ?? '—'}</dd></div>)}</dl>;
}

type DeleteProps = { name: string; remove: (signal: AbortSignal) => Promise<void>; done?: () => void; queryKey?: QueryKey; permissionNotice?: string };
function DeleteDialog({ name, remove, done, close, queryKey, permissionNotice }: DeleteProps & { done: () => void; close: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const id = useId();
  const [confirmation, setConfirmation] = useState('');
  const catalog = useCatalogScope();
  const mutation = useScopedMutation<void, void>(queryKey ?? catalog.key, (_, signal) => remove(signal), () => { close(); done(); });
  const delay = useRetryDelay(mutation.error);
  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);
  return <dialog ref={dialog} className="catalog-dialog" aria-labelledby={`${id}-title`} onCancel={event => { event.preventDefault(); if (!mutation.isPending) close(); }}>
    <h2 id={`${id}-title`}>Delete {name}?</h2>
    <p>This cannot be undone. Related records may prevent deletion. {permissionNotice ?? 'Only an organization owner or admin can delete records.'}</p>
    <form onSubmit={event => {
      event.preventDefault();
      if (confirmation !== name || mutation.isPending || delay > 0) return;
      mutation.mutate();
    }}>
      <label htmlFor={`${id}-confirmation`}>Type {name} to confirm</label>
      <input id={`${id}-confirmation`} value={confirmation} onChange={event => setConfirmation(event.target.value)} disabled={mutation.isPending} autoComplete="off" />
      <ErrorNotice error={mutation.error} />
      <div className="catalog-actions"><button className="secondary-button" type="button" onClick={close} disabled={mutation.isPending} autoFocus>Cancel</button>
        <button className="danger-button" disabled={confirmation !== name || mutation.isPending || delay > 0}>{delay ? `Retry in ${delay}s` : mutation.isPending ? 'Deleting…' : 'Confirm deletion'}</button></div>
    </form>
  </dialog>;
}

export function DeleteAction({ name, remove, done = () => undefined, queryKey, permissionNotice }: DeleteProps) {
  const [open, setOpen] = useState(false);
  return <><button className="danger-button" onClick={() => setOpen(true)}>Delete</button>
    {open && <DeleteDialog name={name} remove={remove} done={done} queryKey={queryKey} permissionNotice={permissionNotice} close={() => setOpen(false)} />}</>;
}
