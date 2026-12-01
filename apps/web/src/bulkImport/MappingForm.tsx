import { useRef, useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate } from 'react-router';
import { useQueryClient } from '@tanstack/react-query';
import { ErrorNotice } from '../shared/Feedback';
import { ApiError } from '../shared/api/apiClient';
import { isObject } from '../shared/json';
import type { PassportSchemaVersion } from '../passports/passportTypes';
import { bulkImportApi } from './bulkImportApi';
import { mappingFormSchema, mappingLabel, mappingProblems, mappingTargets, sampleColumns } from './bulkImportTypes';
import type { CsvReadResult, MappingRow } from './bulkImportTypes';
import { useBulkMutation, useBulkScope } from './useBulkImport';
import { applyRecommendations, recommendationStatus } from './recommendations';
import { rememberImportJob } from './recentImportJob';

export function MappingForm({ file, categoryId, version, preview, setBusy, markSaved }: {
  file: File; categoryId: string; version: PassportSchemaVersion; preview: CsvReadResult; setBusy: (busy: boolean) => void; markSaved: () => void;
}) {
  const { userId, organizationId, key } = useBulkScope(); const navigate = useNavigate(); const client = useQueryClient();
  const headers = preview.header.headers; const targets = mappingTargets(version.definition);
  const nameColumn = headers.find(header => header.trim().toLowerCase() === 'model');
  const form = useForm<{ rows: MappingRow[]; confirmed: boolean }>({ resolver: zodResolver(mappingFormSchema(headers, targets)), defaultValues: { rows: headers.map(source => ({ source, target: source === nameColumn ? 'product.name' : '' })), confirmed: false } });
  const rows = useWatch({ control: form.control, name: 'rows' }); const confirmed = useWatch({ control: form.control, name: 'confirmed' });
  const problems = mappingProblems(rows, headers, targets);
  const locked = useRef(false); const [uncertain, setUncertain] = useState(false);
  const [acceptedId, setAcceptedId] = useState<string | null>(null);
  const suggestions = useBulkMutation((_value: void, signal) => bulkImportApi.suggest({ organizationId, categoryId, schemaVersionId: version.id, columns: sampleColumns(preview) }, signal));
  const submit = useBulkMutation((mapping: Record<string, string>, signal) => bulkImportApi.submit(organizationId, categoryId, version.id, file, mapping, signal), job => {
    setAcceptedId(job.id);
    const remembered = rememberImportJob(userId, organizationId, job.id);
    client.setQueryData([...key, 'job', job.id], job); markSaved();
    navigate(`/bulk-imports/jobs/${job.id}`, { state: { accepted: true, remembered, userId, organizationId } });
  });
  const change = (index: number, target: string) => { form.setValue(`rows.${index}.target`, target, { shouldDirty: true }); form.setValue('confirmed', false); };
  const propertyCount = isObject(version.definition.properties) ? Object.keys(version.definition.properties).length : 0;
  const aiAllowed = headers.length <= 100 && propertyCount + 2 <= 100;
  const disabled = submit.isPending || uncertain || !!acceptedId;
  const recommendations = suggestions.data?.suggestions ?? [];
  const applied = recommendations.filter(suggestion => recommendationStatus(rows, targets, suggestion) === 'Applied').length;
  const allAppliedRows = applyRecommendations(rows, targets, recommendations);
  const canApplyAll = allAppliedRows.some((row, index) => row.target !== rows[index].target);
  return <section className="panel section-body"><h2>Column mapping</h2>
    <p>Choose a CSV column for each product or passport field. Product identifier / SKU and Product name are required catalog fields. The other destinations come from your selected passport template.</p>
    {nameColumn && <p>Model is initially selected as the product name. Review the selection and sample names below before importing.</p>}
    <p>Unmapped columns are retained as raw string-valued passport fields under their original header names. There is no skip-column operation. Boolean values must be true or false; integer values must be whole numbers.</p>
    <div className="bulk-ai"><h3>Optional AI recommendations</h3><p>Requesting suggestions sends column names and the available preview sample values (up to two per column) through the Backend to its configured AI provider. Review every recommendation before applying it.</p>
      {!aiAllowed && <p>AI suggestions support at most 100 columns and 100 available targets. Manual mapping remains available.</p>}
      <button type="button" className="secondary-button" disabled={!aiAllowed || suggestions.isPending || disabled} aria-busy={suggestions.isPending} onClick={() => suggestions.mutate()}>{suggestions.isPending ? 'Requesting suggestions…' : 'Suggest mapping with AI'}</button>
      <ErrorNotice error={suggestions.error} />{suggestions.error && <p>AI is unavailable. Continue with manual mapping below.</p>}
      {suggestions.data && <>
        <p role="status" aria-live="polite">{applied} of {recommendations.length} recommendations applied.</p>
        {!!recommendations.length && <progress className="bulk-recommendation-progress" aria-label="Recommendations applied" value={applied} max={recommendations.length} />}
        <div className="catalog-actions"><button type="button" className="secondary-button" disabled={disabled || !canApplyAll} onClick={() => { form.setValue('rows', allAppliedRows, { shouldDirty: true }); form.setValue('confirmed', false); }}>Apply all recommendations</button>
          <button type="button" className="secondary-button" disabled={disabled} onClick={() => suggestions.reset()}>Dismiss recommendations</button></div>
        <p>Apply all fills only available, nonconflicting targets. Existing mappings are kept. To move a CSV column, clear its current selection first, then select it for another field.</p>
        <div className="table-scroll" tabIndex={0} role="region" aria-label="AI recommendations"><table><thead><tr><th scope="col">Product / passport field</th><th scope="col">Suggested CSV column</th><th scope="col">Status / Action</th></tr></thead><tbody>
          {recommendations.map((suggestion, index) => {
            const status = recommendationStatus(rows, targets, suggestion);
            return <tr key={index} className={status === 'Applied' ? 'bulk-recommendation-applied' : undefined}><th scope="row"><span title={suggestion.target}>{mappingLabel(suggestion.target, targets)}</span></th><td>{suggestion.source}</td><td>
              {status === 'Applied' ? <span className="bulk-success"><span aria-hidden="true">&#10003; </span>Applied</span> : status === 'Available' ? <button type="button" className="secondary-button" disabled={disabled} aria-label={`Apply recommendation for ${suggestion.source}`} onClick={() => change(headers.indexOf(suggestion.source), suggestion.target)}>Apply recommendation</button> : <span>{status}</span>}
            </td></tr>;
          })}
        </tbody></table></div>
        {!recommendations.length && <p>No recommendations returned.</p>}
        <p>AI left unmapped: {suggestions.data.unmappedHeaders.join(', ') || 'none'}.</p>
      </>}
    </div>
    <form onSubmit={event => { void form.handleSubmit(async values => {
      if (locked.current) return; locked.current = true; setBusy(true);
      try { await submit.mutateAsync(Object.fromEntries(values.rows.filter(row => row.target).map(row => [row.source, row.target]))); }
      catch (error) {
        if (error instanceof ApiError && error.status >= 400 && error.status < 500 && error.status !== 408) { locked.current = false; setBusy(false); }
        else setUncertain(true);
      }
    })(event); }}>
      <fieldset disabled={disabled}><legend className="sr-only">Confirmed import mapping</legend>
        <div className="table-scroll" tabIndex={0} role="region" aria-label="Column mapping"><table><thead><tr><th scope="col">Product / passport field</th><th scope="col">CSV column</th></tr></thead><tbody>{targets.map((target, index) => {
          const selected = rows.find(row => row.target === target.value)?.source ?? '';
          return <tr key={target.value}><th scope="row"><label htmlFor={`mapping-${index}`}>{mappingLabel(target.value, targets)}</label></th><td><select id={`mapping-${index}`} value={selected} onChange={event => {
            const source = event.target.value;
            form.setValue('rows', rows.map(row => ({ ...row, target: row.source === source ? target.value : row.target === target.value ? '' : row.target })), { shouldDirty: true });
            form.setValue('confirmed', false);
          }}><option value="">Select a CSV column</option>{rows.map(row => <option key={row.source} value={row.source} disabled={!!row.target && row.target !== target.value}>{row.source}{row.target && row.target !== target.value ? ' (already mapped)' : ''}</option>)}</select></td></tr>;
        })}</tbody></table></div>
        <h3>Product name preview</h3><ul>{preview.rows.map(row => { const name = rows.find(item => item.target === 'product.name'); const index = name ? headers.indexOf(name.source) : -1; return <li key={row.rowNumber}>{index >= 0 ? row.values[index] : 'Select a CSV column for Product name.'}</li>; })}</ul>
        <h3>Mapping review</h3><ul>{targets.map(target => <li key={target.value}>{mappingLabel(target.value, targets)}: {rows.find(row => row.target === target.value)?.source || 'No CSV column selected'}</li>)}</ul>
        <p><strong>Currently unmapped columns:</strong> {rows.filter(row => !row.target).map(row => row.source).join(', ') || 'none'}. These are saved in the draft as text under their original column names. A template that forbids additional fields will reject them during validation. If validation succeeds, publishing the draft makes these fields public too.</p>
        <button type="button" className="secondary-button" disabled={!rows.some(row => row.target)} onClick={() => { if (window.confirm('Reset all mappings? This clears manual changes and applied recommendations.')) form.reset({ rows: headers.map(source => ({ source, target: '' })), confirmed: false }); }}>Reset mapping</button>
        <label className="bulk-confirm"><input type="checkbox" {...form.register('confirmed')} /> I reviewed and confirm this mapping.</label>
        {form.formState.errors.confirmed && <p role="alert">{form.formState.errors.confirmed.message}</p>}
        <p>Import creates Products, Passports and Drafts. It does not publish passports. The Backend checks the entire file after accepting the job; duplicate product identifiers or invalid values can fail the job.</p>
        <div id="import-blockers" className="bulk-validation" aria-live="polite">{(problems.length > 0 || !confirmed) && <><strong>Before you can submit:</strong><ul>{problems.map(problem => <li key={problem}>{problem}</li>)}{!confirmed && <li>Mapping confirmation required. Review and confirm the mapping above.</li>}</ul></>}</div>
        <button className="primary-button" type="submit" aria-describedby="import-blockers" aria-busy={submit.isPending} disabled={!confirmed || !!problems.length || disabled}>{submit.isPending && <span className="bulk-spinner" aria-hidden="true" />}Submit import job</button>
      </fieldset>
      {submit.isPending && !acceptedId && <div role="status" aria-live="polite"><strong>Submitting import job...</strong><p>Uploading CSV and waiting for server confirmation.</p></div>}
      {acceptedId && <p role="status" className="bulk-success">Your import job has been accepted by the server. <Link to={`/bulk-imports/jobs/${acceptedId}`}>Open job status: {acceptedId}</Link></p>}
      {!uncertain && <ErrorNotice error={submit.error} />}
      {uncertain && <div role="alert"><p>The submission outcome is unknown. The server may have accepted the job. Check a known job ID before resubmitting; a new submission may create a duplicate job.</p><button type="button" className="secondary-button" onClick={() => { if (window.confirm('Submit again only after checking the previous outcome. Allow a new submission?')) { locked.current = false; setUncertain(false); setBusy(false); submit.reset(); } }}>Allow a new submission</button></div>}
    </form>
  </section>;
}
