import { useEffect, useId, useRef } from 'react';
import { ErrorNotice } from '../shared/Feedback';

export function PublishDialog({ title, pending, error, disabled, close, confirm }: { title: string; pending: boolean; error: unknown; disabled: boolean; close: () => void; confirm: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null); const id = useId();
  useEffect(() => { const element = dialog.current; element?.showModal(); return () => element?.close(); }, []);
  return <dialog ref={dialog} className="catalog-dialog" aria-labelledby={id} onCancel={event => { event.preventDefault(); if (!pending) close(); }}>
    <h2 id={id}>Publish {title}?</h2><p>This makes the passport data publicly accessible without signing in. All fields, including additional/custom fields allowed by the schema, become public. Do not publish confidential company data. It replaces the current published data and deletes this draft after success.</p><p>Publishing requires OWNER or ADMIN. The server checks your permissions.</p>
    <ErrorNotice error={error} /><div className="catalog-actions"><button type="button" className="secondary-button" disabled={pending} autoFocus onClick={close}>Cancel</button><button type="button" className="primary-button" disabled={pending || disabled} onClick={confirm}>{pending ? 'Publishing…' : 'Confirm publication'}</button></div>
  </dialog>;
}
