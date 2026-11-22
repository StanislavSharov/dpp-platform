import { useState } from 'react';
import { useForm } from 'react-hook-form';
import type { UseFormReturn } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { Field, SaveActions, QueryMessage } from '../catalog/CatalogUI';
import { ApiError } from '../shared/api/apiClient';
import { useRetryDelay } from '../shared/useRetryDelay';
import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { passportApi } from './passportApi';
import { draftEditorSchema } from './passportTypes';
import type { DraftEditorValues, PassportDraft } from './passportTypes';
import { usePassportMutation, usePassportScope } from './usePassports';
import { SchemaSelector } from './SchemaSelector';

const valuesFor = (draft: PassportDraft) => ({ title: draft.title, json: JSON.stringify(draft.data, null, 2) });
function EditorFields({ form, disabled }: { form: UseFormReturn<DraftEditorValues>; disabled: boolean }) {
  return <>
    <Field label="Draft title" registration={form.register('title')} error={form.formState.errors.title?.message} disabled={disabled} maxLength={120} />
    <div className="form-field"><label htmlFor="draft-json">JSON data</label>
      <textarea id="draft-json" className="draft-json-editor" {...form.register('json')} disabled={disabled} rows={18} spellCheck={false} autoCapitalize="off" aria-invalid={!!form.formState.errors.json} aria-describedby="draft-json-help draft-json-error" />
      <p id="draft-json-help" className="field-help">Enter a JSON object. Schema validation and publication are separate steps.</p>
      <p id="draft-json-error" className="field-error">{form.formState.errors.json?.message}</p>
      <button type="button" className="secondary-button" disabled={disabled} onClick={async () => {
        if (await form.trigger('json')) form.setValue('json', JSON.stringify(JSON.parse(form.getValues('json')), null, 2), { shouldDirty: true });
      }}>Format JSON</button>
    </div>
  </>;
}
export function CreateDraftForm({ passportId, categoryId, cancel }: { passportId: string; categoryId: string; cancel: () => void }) {
  const { organizationId } = usePassportScope();
  const [schemaVersionId, setSchemaVersionId] = useState('');
  const form = useForm<DraftEditorValues>({ resolver: zodResolver(draftEditorSchema), defaultValues: { title: '', json: '{}' } });
  const guard = useUnsavedChanges(form.formState.isDirty || !!schemaVersionId);
  const navigate = useNavigate();
  const mutation = usePassportMutation((values: DraftEditorValues, signal) => passportApi.createDraft(organizationId, passportId, { title: values.title, data: JSON.parse(values.json), schemaVersionId }, signal), draft => {
    guard.markSaved(); navigate(`/passports/${passportId}/drafts/${draft.id}`);
  });
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form draft-form" aria-label="Create draft" noValidate onSubmit={form.handleSubmit(values => { if (schemaVersionId && !mutation.isPending && !delay) mutation.mutate(values); })}>
    <h2>Create draft</h2><SchemaSelector categoryId={categoryId} value={schemaVersionId} onChange={setSchemaVersionId} disabled={mutation.isPending} />
    <EditorFields form={form} disabled={mutation.isPending} />
    <SaveActions pending={mutation.isPending} error={mutation.error} disabled={!schemaVersionId} label="Create draft" cancel={() => { if (guard.confirmDiscard()) cancel(); }} />
  </form>;
}
export function EditDraftForm({ draft }: { draft: PassportDraft }) {
  const { organizationId, key } = usePassportScope();
  const client = useQueryClient();
  // The editable baseline is deliberately independent of background query refreshes.
  const [baseline, setBaseline] = useState(draft);
  const [saved, setSaved] = useState(false);
  const form = useForm<DraftEditorValues>({ resolver: zodResolver(draftEditorSchema), defaultValues: valuesFor(draft) });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = usePassportMutation((values: DraftEditorValues, signal) => passportApi.updateDraft(organizationId, draft.passportId, draft.id, { title: values.title, data: JSON.parse(values.json), expectedVersion: baseline.version }, signal), updated => {
    setBaseline(updated); form.reset(valuesFor(updated)); guard.markSaved(); setSaved(true);
  });
  const conflict = mutation.error instanceof ApiError && mutation.error.status === 409;
  const latest = useQuery({ queryKey: [...key, 'conflict', draft.passportId, draft.id, baseline.version], queryFn: ({ signal }) => passportApi.draft(organizationId, draft.passportId, draft.id, signal), enabled: false, gcTime: 0 });
  const delay = useRetryDelay(mutation.error);
  const resolve = (keepLocal: boolean) => {
    if (!latest.data) return;
    const local = form.getValues();
    client.setQueryData([...key, 'detail', draft.passportId, 'draft', draft.id], latest.data);
    setBaseline(latest.data); form.reset(valuesFor(latest.data));
    if (keepLocal) {
      form.setValue('title', local.title, { shouldDirty: true }); form.setValue('json', local.json, { shouldDirty: true });
    } else guard.markSaved();
    mutation.reset(); setSaved(false);
  };
  return <form className="compact-form catalog-form draft-form" aria-label="Edit draft" noValidate onSubmit={form.handleSubmit(values => {
    if (!mutation.isPending && !conflict && !delay) { setSaved(false); mutation.mutate(values); }
  })}>
    <h2>Edit draft</h2>
    <p>Editing version {baseline.version} · {baseline.status} · Updated {new Date(baseline.updatedAt).toLocaleString()}</p>
    {baseline.status === 'VALIDATED' && <p>Saving changes resets this draft to DRAFT.</p>}
    {form.formState.isDirty && <p role="status">Unsaved changes</p>}
    {saved && !form.formState.isDirty && <p role="status">Draft saved. Version {baseline.version}.</p>}
    {draft.version !== baseline.version && !conflict && <p>A newer server version is available. Your edits have been kept; saving will check for a conflict.</p>}
    <EditorFields form={form} disabled={mutation.isPending} />
    {conflict && <section className="draft-conflict" aria-label="Editing conflict">
      <h3>This draft changed on the server</h3><p>Your title and JSON have been kept. Load the current version, then choose whether to keep your edits or replace them with the server data. Nothing is saved automatically.</p>
      <button type="button" className="secondary-button" disabled={latest.isFetching} onClick={() => { void latest.refetch(); }}>Load current version</button>
      <QueryMessage pending={latest.isFetching} error={latest.error} retry={() => { void latest.refetch(); }} fetching={latest.isFetching} />
      {latest.data && !latest.isFetching && !latest.error && <>
        <h4>Server version {latest.data.version}: {latest.data.title}</h4><pre className="passport-json">{JSON.stringify(latest.data.data, null, 2)}</pre>
        <div className="catalog-actions"><button className="secondary-button" type="button" onClick={() => resolve(true)}>Keep my edits with version {latest.data.version}</button><button className="secondary-button" type="button" onClick={() => { if (window.confirm('Replace your entered title and JSON with the server version?')) resolve(false); }}>Use server version</button></div>
      </>}
    </section>}
    <SaveActions pending={mutation.isPending} error={mutation.error} disabled={conflict || !form.formState.isDirty} cancel={() => {
      if (guard.confirmDiscard()) { form.reset(valuesFor(baseline)); setSaved(false); }
    }} />
  </form>;
}
