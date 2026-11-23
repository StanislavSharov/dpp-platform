import { useMemo, useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import type { UseFormReturn } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router';
import { Field, SaveActions, QueryMessage } from '../catalog/CatalogUI';
import { ApiError } from '../shared/api/apiClient';
import { useRetryDelay } from '../shared/useRetryDelay';
import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { passportApi } from './passportApi';
import { draftEditorSchema } from './passportTypes';
import type { DraftEditorValues, PassportDraft } from './passportTypes';
import { usePassportMutation, usePassportScope } from './usePassports';
import { SchemaSelector } from './SchemaSelector';
import { changedNumbers, isObject, jsonObject, parseJson, stringifyJson } from '../shared/json';
import { DynamicForm } from './DynamicForm';
import type { DraftValidationResult, ValidationError } from './passportTypes';
import { PublishDialog } from './PublishDialog';
import { usePermissions } from '../access/access';

const valuesFor = (draft: PassportDraft) => ({ title: draft.title, json: stringifyJson(draft.data, 2) });
function EditorFields({ form, disabled, schemaVersionId, errors = [], pendingNumber = false, onPendingChange }: { form: UseFormReturn<DraftEditorValues>; disabled: boolean; schemaVersionId?: string; errors?: ValidationError[]; pendingNumber?: boolean; onPendingChange?: (pending: boolean) => void }) {
  const { key } = usePassportScope();
  const definition = useQuery({ queryKey: [...key, 'schema-version', schemaVersionId], queryFn: ({ signal }) => passportApi.schemaVersion(schemaVersionId!, signal), enabled: !!schemaVersionId });
  const [mode, setMode] = useState<'form' | 'json'>(schemaVersionId ? 'form' : 'json');
  const json = useWatch({ control: form.control, name: 'json' });
  const parsed = useMemo(() => { try { const data = parseJson(json); return isObject(data) ? { data, error: null } : { data: null, error: 'Data must be a JSON object.' }; } catch (error) { return { data: null, error: error instanceof Error ? error.message : 'Invalid JSON.' }; } }, [json]);
  return <>
    <Field label="Draft title" registration={form.register('title')} error={form.formState.errors.title?.message} disabled={disabled} maxLength={120} />
    {schemaVersionId && <div className="catalog-actions editor-modes" role="group" aria-label="Data editor mode"><button type="button" className="secondary-button" aria-pressed={mode === 'form'} disabled={disabled || !!parsed.error || pendingNumber} onClick={() => setMode('form')}>Form</button><button type="button" className="secondary-button" aria-pressed={mode === 'json'} disabled={disabled || pendingNumber} onClick={() => setMode('json')}>Advanced JSON</button></div>}
    {mode === 'form' && <>
      <QueryMessage pending={definition.isPending} error={definition.error} retry={() => { void definition.refetch(); }} fetching={definition.isFetching} />
      {parsed.error && <p role="alert">{parsed.error} Switch to advanced JSON to correct it; your text has been kept.</p>}
      {definition.data && parsed.data && onPendingChange && <DynamicForm schema={definition.data.definition} value={parsed.data} onChange={value => form.setValue('json', stringifyJson(value, 2), { shouldDirty: true, shouldValidate: true })} disabled={disabled} errors={errors} onPendingChange={onPendingChange} />}
    </>}
    {mode === 'json' && <div className="form-field"><label htmlFor="draft-json">JSON data</label>
      <textarea id="draft-json" className="draft-json-editor" {...form.register('json')} disabled={disabled} rows={18} spellCheck={false} autoCapitalize="off" aria-invalid={!!form.formState.errors.json} aria-describedby="draft-json-help draft-json-error" />
      <p id="draft-json-help" className="field-help">Enter a JSON object. Numbers keep their exact digits. Duplicate keys are rejected. Save before server validation.</p>
      <p id="draft-json-error" className="field-error">{form.formState.errors.json?.message}</p>
      <button type="button" className="secondary-button" disabled={disabled} onClick={() => {
        const text = form.getValues('json');
        if (draftEditorSchema.shape.json.safeParse(text).success) form.setValue('json', stringifyJson(parseJson(text), 2), { shouldDirty: true });
        else void form.trigger('json');
      }}>Format JSON</button>
    </div>}
  </>;
}
export function CreateDraftForm({ passportId, categoryId, cancel }: { passportId: string; categoryId: string; cancel: () => void }) {
  const { organizationId } = usePassportScope();
  const [schemaVersionId, setSchemaVersionId] = useState('');
  const [createdWithChanges, setCreatedWithChanges] = useState<PassportDraft | null>(null);
  const form = useForm<DraftEditorValues>({ resolver: zodResolver(draftEditorSchema), defaultValues: { title: '', json: '{}' } });
  const guard = useUnsavedChanges(form.formState.isDirty || !!schemaVersionId);
  const navigate = useNavigate();
  const mutation = usePassportMutation(async (values: DraftEditorValues, signal) => ({ draft: await passportApi.createDraft(organizationId, passportId, { title: values.title, data: jsonObject.parse(parseJson(values.json)), schemaVersionId }, signal), submitted: values }), ({ draft, submitted }) => {
    if (changedNumbers(parseJson(submitted.json), draft.data).length) { setCreatedWithChanges(draft); return; }
    guard.markSaved(); navigate(`/passports/${passportId}/drafts/${draft.id}`);
  });
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form draft-form" aria-label="Create draft" noValidate onSubmit={form.handleSubmit(values => { if (schemaVersionId && !createdWithChanges && !mutation.isPending && !delay) mutation.mutate(values); })}>
    <h2>Create draft</h2><SchemaSelector categoryId={categoryId} value={schemaVersionId} onChange={setSchemaVersionId} disabled={mutation.isPending} />
    <EditorFields form={form} disabled={mutation.isPending} />
    {createdWithChanges && <div role="alert"><p>The draft was created, but the server returned different numeric values. Your exact input is still above for review and copying. Creation is disabled to avoid duplicates.</p><details><summary>Returned server data</summary><pre className="passport-json">{stringifyJson(createdWithChanges.data, 2)}</pre></details><Link to={`/passports/${passportId}/drafts/${createdWithChanges.id}`}>Open created draft</Link></div>}
    <SaveActions pending={mutation.isPending} error={mutation.error} disabled={!schemaVersionId || !!createdWithChanges} label="Create draft" cancel={() => { if (guard.confirmDiscard()) cancel(); }} />
  </form>;
}
export function EditDraftForm({ draft, owner }: { draft: PassportDraft; owner?: symbol }) {
  const { canManage } = usePermissions();
  const { organizationId, key } = usePassportScope();
  const client = useQueryClient();
  const navigate = useNavigate();
  // The editable baseline is deliberately independent of background query refreshes.
  const [baseline, setBaseline] = useState(draft);
  const [saved, setSaved] = useState(false);
  const [pendingNumber, setPendingNumber] = useState(false);
  const [validation, setValidation] = useState<DraftValidationResult | null>(null);
  const [publishing, setPublishing] = useState(false);
  const [editorRevision, setEditorRevision] = useState(0);
  const [numericChanges, setNumericChanges] = useState<string[]>([]);
  const form = useForm<DraftEditorValues>({ resolver: zodResolver(draftEditorSchema), defaultValues: valuesFor(draft) });
  const dirty = form.formState.isDirty || pendingNumber;
  const guard = useUnsavedChanges(dirty, owner);
  const mutation = usePassportMutation(async (values: DraftEditorValues, signal) => ({ updated: await passportApi.updateDraft(organizationId, draft.passportId, draft.id, { title: values.title, data: jsonObject.parse(parseJson(values.json)), expectedVersion: baseline.version }, signal), submitted: values }), ({ updated, submitted }) => {
    const changes = changedNumbers(parseJson(submitted.json), updated.data);
    setNumericChanges(changes); setBaseline(updated); form.reset(valuesFor(updated)); setValidation(null);
    client.setQueryData([...key, 'detail', draft.passportId, 'draft', draft.id], updated);
    if (changes.length) {
      form.setValue('title', submitted.title, { shouldDirty: true }); form.setValue('json', submitted.json, { shouldDirty: true }); setSaved(false);
    } else { guard.markSaved(); setSaved(true); }
  });
  const validate = usePassportMutation<DraftValidationResult, void>((_, signal) => passportApi.validate(organizationId, draft.passportId, draft.id, baseline.version, signal), result => {
    const updated = { ...baseline, status: result.draftStatus, version: result.version };
    setBaseline(updated); setValidation(result); setSaved(false);
    client.setQueryData([...key, 'detail', draft.passportId, 'draft', draft.id], updated);
  });
  const publish = usePassportMutation((_: void, signal) => passportApi.publish(organizationId, draft.passportId, draft.id, baseline.version, signal), passport => {
    client.setQueryData([...key, 'detail', draft.passportId], passport);
    client.removeQueries({ queryKey: [...key, 'detail', draft.passportId, 'draft', draft.id], exact: true });
    void client.invalidateQueries({ queryKey: ['public-passport', passport.id] });
    guard.markSaved(); navigate(`/passports/${passport.id}`, { replace: true, state: { published: true } });
  });
  const actionError = mutation.error ?? validate.error ?? publish.error;
  const conflict = [mutation.error, validate.error, publish.error].some(error => error instanceof ApiError && error.status === 409);
  const busy = mutation.isPending || validate.isPending || publish.isPending;
  const latest = useQuery({ queryKey: [...key, 'conflict', draft.passportId, draft.id, baseline.version], queryFn: ({ signal }) => passportApi.draft(organizationId, draft.passportId, draft.id, signal), enabled: false, gcTime: 0 });
  const delay = useRetryDelay(actionError);
  const resolve = (keepLocal: boolean) => {
    if (!latest.data) return;
    const local = form.getValues();
    client.setQueryData([...key, 'detail', draft.passportId, 'draft', draft.id], latest.data);
    setBaseline(latest.data); form.reset(valuesFor(latest.data));
    if (keepLocal) {
      form.setValue('title', local.title, { shouldDirty: true }); form.setValue('json', local.json, { shouldDirty: true });
    } else guard.markSaved();
    mutation.reset(); validate.reset(); publish.reset(); setValidation(null); setNumericChanges([]); setSaved(false); setEditorRevision(value => value + 1); setPendingNumber(false);
  };
  return <form className="compact-form catalog-form draft-form" aria-label="Edit draft" noValidate onSubmit={form.handleSubmit(values => {
    if (!busy && !pendingNumber && !conflict && !delay) { setSaved(false); validate.reset(); publish.reset(); mutation.mutate(values); }
  })}>
    <h2>Edit draft</h2>
    <p>Editing version {baseline.version} · {baseline.status} · Updated {new Date(baseline.updatedAt).toLocaleString()}</p>
    {baseline.status === 'VALIDATED' && <p>Saving changes resets this draft to DRAFT.</p>}
    {dirty && <p role="status">Unsaved changes — save before validating or publishing.</p>}
    {saved && !form.formState.isDirty && <p role="status">Draft saved. Version {baseline.version}.</p>}
    {numericChanges.length > 0 && <section role="alert" className="draft-conflict"><h3>The server returned different numeric values</h3><p>Your exact input has been kept in the editor. Review these paths before continuing: {numericChanges.join(', ')}.</p><details><summary>Returned server data</summary><pre className="passport-json">{stringifyJson(baseline.data, 2)}</pre></details><button type="button" className="secondary-button" disabled={busy} onClick={() => { if (window.confirm('Replace your exact input with the data returned by the server?')) { form.reset(valuesFor(baseline)); setNumericChanges([]); setEditorRevision(value => value + 1); setPendingNumber(false); guard.markSaved(); } }}>Use returned server data</button></section>}
    {draft.version !== baseline.version && !conflict && <p>A newer server version is available. Your edits have been kept; saving will check for a conflict.</p>}
    <EditorFields key={`${baseline.id}-${baseline.version}-${editorRevision}`} form={form} disabled={busy || publishing} schemaVersionId={draft.schemaVersionId} errors={dirty ? [] : validation?.errors} pendingNumber={pendingNumber} onPendingChange={setPendingNumber} />
    {validation && <section aria-label="Validation result" className="validation-summary" role={validation.valid ? 'status' : 'alert'}><h3>{validation.valid ? 'Server validation passed' : 'Server validation found issues'}</h3>
      <p>Result for saved version {validation.version}.{dirty && ' You have newer unsaved edits; save and validate again.'}</p>
      {validation.errors.length > 0 && <ul>{validation.errors.map((error, index) => <li key={index}><strong>{error.path || 'Document'}</strong> — {error.message} ({error.keyword})</li>)}</ul>}
    </section>}
    {conflict && <section className="draft-conflict" aria-label="Editing conflict">
      <h3>This draft changed on the server</h3><p>Your title and JSON have been kept. Load the current version, then choose whether to keep your edits or replace them with the server data. Nothing is saved automatically.</p>
      <button type="button" className="secondary-button" disabled={latest.isFetching} onClick={() => { void latest.refetch(); }}>Load current version</button>
      <QueryMessage pending={latest.isFetching} error={latest.error} retry={() => { void latest.refetch(); }} fetching={latest.isFetching} />
      {latest.data && !latest.isFetching && !latest.error && <>
        <h4>Server version {latest.data.version}: {latest.data.title}</h4><pre className="passport-json">{stringifyJson(latest.data.data, 2)}</pre>
        <div className="catalog-actions"><button className="secondary-button" type="button" disabled={pendingNumber} onClick={() => resolve(true)}>Keep my edits with version {latest.data.version}</button><button className="secondary-button" type="button" onClick={() => { if (window.confirm('Replace your entered title and JSON with the server version?')) resolve(false); }}>Use server version</button></div>
      </>}
    </section>}
    <SaveActions pending={busy} error={actionError} disabled={conflict || pendingNumber || !form.formState.isDirty || publishing} cancel={() => {
      if (guard.confirmDiscard()) { form.reset(valuesFor(baseline)); setSaved(false); setEditorRevision(value => value + 1); setPendingNumber(false); }
    }} />
    <div className="catalog-actions draft-lifecycle"><button type="button" className="secondary-button" disabled={busy || dirty || conflict || delay > 0} onClick={() => { mutation.reset(); publish.reset(); validate.mutate(); }}>{validate.isPending ? 'Validating…' : 'Validate saved draft'}</button>
      {canManage && baseline.status === 'VALIDATED' && <button type="button" className="primary-button" disabled={busy || dirty || conflict || delay > 0} onClick={() => setPublishing(true)}>Publish draft</button>}
    </div>
    {canManage && publishing && <PublishDialog title={baseline.title} pending={publish.isPending} error={publish.error} disabled={dirty || conflict || delay > 0 || baseline.status !== 'VALIDATED'} close={() => setPublishing(false)} confirm={() => { if (!dirty && !busy && !conflict && !delay && baseline.status === 'VALIDATED') publish.mutate(); }} />}
  </form>;
}
