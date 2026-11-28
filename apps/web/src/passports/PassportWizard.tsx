import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router';
import type { Product } from '../catalog/catalogTypes';
import { QueryMessage, SaveActions } from '../catalog/CatalogUI';
import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { useRetryDelay } from '../shared/useRetryDelay';
import { changedNumbers, jsonObject, parseJson, stringifyJson } from '../shared/json';
import type { JsonObject } from '../shared/json';
import { draftEditorSchema } from './passportTypes';
import type { DraftEditorValues, PassportDraft } from './passportTypes';
import { passportApi } from './passportApi';
import { usePassportMutation, usePassportScope } from './usePassports';
import { SchemaSelector } from './SchemaSelector';
import { EditorFields } from './DraftForms';
import { CsvSource, ProductSource } from './CreationSources';
import { fillMissing } from './creationData';

export function PassportWizard({ product, passportId, cancel }: { product: Product; passportId?: string; cancel: () => void }) {
  const { organizationId, key } = usePassportScope();
  const navigate = useNavigate();
  const [step, setStep] = useState(0);
  const [schemaVersionId, setSchemaVersionId] = useState('');
  const [source, setSource] = useState('manual');
  const [pending, setPending] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [created, setCreated] = useState<PassportDraft>();
  const form = useForm<DraftEditorValues>({ resolver: zodResolver(draftEditorSchema), defaultValues: { title: product.name.slice(0, 120), json: '{}' } });
  const guard = useUnsavedChanges(form.formState.isDirty || !!schemaVersionId);
  const definition = useQuery({ queryKey: [...key, 'schema-version', schemaVersionId], queryFn: ({ signal }) => passportApi.schemaVersion(schemaVersionId!, signal), enabled: !!schemaVersionId });
  const template = useQuery({ queryKey: [...key, 'schema', definition.data?.schemaId], queryFn: ({ signal }) => passportApi.schema(definition.data!.schemaId, signal), enabled: !!definition.data });
  const create = usePassportMutation(async (values: DraftEditorValues, signal) => {
    const payload = { title: values.title, data: jsonObject.parse(parseJson(values.json)), schemaVersionId };
    return { draft: passportId ? await passportApi.createDraft(organizationId, passportId, payload, signal) : await passportApi.createProductDraft(organizationId, product.id, payload, signal), submitted: payload.data };
  }, ({ draft, submitted }) => {
    if (changedNumbers(submitted, draft.data).length) { setCreated(draft); return; }
    guard.markSaved(); navigate(`/passports/${draft.passportId}/drafts/${draft.id}`);
  });
  const delay = useRetryDelay(create.error);
  const apply = (value: JsonObject) => {
    if (!draftEditorSchema.shape.json.safeParse(form.getValues('json')).success) { setStep(2); void form.trigger('json'); return; }
    form.setValue('json', stringifyJson(fillMissing(jsonObject.parse(parseJson(form.getValues('json'))), value), 2), { shouldDirty: true, shouldValidate: true });
    setConfirmed(false); setStep(2);
  };
  const next = async () => {
    if (step === 2 && !await form.trigger()) return;
    setConfirmed(false); setStep(step + 1);
  };
  return <form className="compact-form catalog-form draft-form" aria-label="Create draft" noValidate onSubmit={form.handleSubmit(values => {
    if (step === 3 && confirmed && !pending && !created && !create.isPending && !delay && definition.isSuccess) create.mutate(values);
  })}>
    <h2>Create passport for {product.name}</h2>
    <ol className="wizard-steps" aria-label="Creation progress">{['Select template', 'Select data source', 'Review data', 'Create draft'].map((label, index) => <li key={label} aria-current={step === index ? 'step' : undefined}>{label}</li>)}</ol>
    <div hidden={step !== 0}><h3>1. Select passport template</h3><p>Choose the template and its fixed version. The selected version will remain attached to this draft.</p><SchemaSelector categoryId={product.categoryId} value={schemaVersionId} onChange={id => { setSchemaVersionId(id); setConfirmed(false); }} disabled={create.isPending} /></div>
    {schemaVersionId && <p>Selected template: {template.data?.name ?? 'Passport template'} · Version {definition.data?.versionNumber ?? 'Loading…'} · {schemaVersionId}</p>}
    {step > 0 && <QueryMessage pending={definition.isPending} error={definition.error} fetching={definition.isFetching} retry={() => { void definition.refetch(); }} />}
    {step === 1 && definition.data && <><h3>2. Select data source</h3><div className="form-field"><label htmlFor="passport-source">How would you like to enter data?</label><select id="passport-source" value={source} onChange={event => setSource(event.target.value)}><option value="manual">Fill in manually</option><option value="csv">Import from CSV</option><option value="product">Use existing Product Data</option></select></div>
      {source === 'manual' && <p>Continue to fill in the template’s fields. Advanced JSON is available if needed.</p>}
      {source === 'csv' && <CsvSource key={schemaVersionId} product={product} schemaVersionId={schemaVersionId} schema={definition.data.definition} apply={apply} />}
      {source === 'product' && <ProductSource product={product} schema={definition.data.definition} apply={apply} />}
    </>}
    {step === 2 && definition.data && <><h3>3. Review and edit data</h3><p>Missing required fields are marked below. You can save unfinished work as a draft; server validation is required before publication.</p><EditorFields key={schemaVersionId} form={form} schemaVersionId={schemaVersionId} disabled={false} pendingNumber={pending} onPendingChange={setPending} /></>}
    {step === 3 && <><h3>4. Confirm draft creation</h3><p><strong>{form.getValues('title')}</strong> for {product.name} ({product.identifier}). Nothing is published at this step.</p><p>Additional fields are retained. A strict template may reject them during validation. Publishing later makes the entire validated document, including allowed additional fields, public.</p><details><summary>Review complete JSON document</summary><pre className="passport-json">{form.getValues('json')}</pre></details><label><input type="checkbox" checked={confirmed} disabled={create.isPending || !!created} onChange={event => setConfirmed(event.target.checked)} /> I have reviewed the data and selected template version.</label></>}
    {created && <div role="alert"><p>The draft was created, but the server returned different numeric values. Your input is retained above. Review before continuing.</p><pre className="passport-json">{stringifyJson(created.data, 2)}</pre><Link to={`/passports/${created.passportId}/drafts/${created.id}`}>Open created draft</Link></div>}
    <div className="catalog-actions">{step > 0 && <button type="button" className="secondary-button" disabled={pending || create.isPending || !!created} onClick={() => { setConfirmed(false); setStep(step - 1); }}>Back</button>}{step < 3 && <button type="button" className="primary-button" disabled={!schemaVersionId || !definition.isSuccess || pending || (step === 1 && source !== 'manual')} onClick={() => { void next(); }}>Continue</button>}</div>
    {step === 3 ? <SaveActions pending={create.isPending} error={create.error} disabled={!confirmed || !!created || !definition.isSuccess} label="Create draft" cancel={() => { if (guard.confirmDiscard()) cancel(); }} /> : <button type="button" className="secondary-button" onClick={() => { if (guard.confirmDiscard()) cancel(); }}>Cancel</button>}
  </form>;
}
