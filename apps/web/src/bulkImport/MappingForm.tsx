import { useRef, useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router';
import { useQueryClient } from '@tanstack/react-query';
import { ErrorNotice } from '../shared/Feedback';
import { ApiError } from '../shared/api/apiClient';
import { isObject } from '../shared/json';
import type { PassportSchemaVersion } from '../passports/passportTypes';
import { bulkImportApi } from './bulkImportApi';
import { mappingFormSchema, mappingProblems, mappingTargets, sampleColumns } from './bulkImportTypes';
import type { CsvReadResult, MappingRow } from './bulkImportTypes';
import { useBulkMutation, useBulkScope } from './useBulkImport';

export function MappingForm({ file, categoryId, version, preview, setBusy, markSaved }: {
  file: File; categoryId: string; version: PassportSchemaVersion; preview: CsvReadResult; setBusy: (busy: boolean) => void; markSaved: () => void;
}) {
  const { organizationId, key } = useBulkScope(); const navigate = useNavigate(); const client = useQueryClient();
  const headers = preview.header.headers; const targets = mappingTargets(version.definition);
  const form = useForm<{ rows: MappingRow[]; confirmed: boolean }>({ resolver: zodResolver(mappingFormSchema(headers, targets)), defaultValues: { rows: headers.map(source => ({ source, target: '' })), confirmed: false } });
  const rows = useWatch({ control: form.control, name: 'rows' }); const confirmed = useWatch({ control: form.control, name: 'confirmed' });
  const problems = mappingProblems(rows, headers, targets);
  const locked = useRef(false); const [uncertain, setUncertain] = useState(false);
  const suggestions = useBulkMutation((_value: void, signal) => bulkImportApi.suggest({ organizationId, categoryId, schemaVersionId: version.id, columns: sampleColumns(preview) }, signal));
  const submit = useBulkMutation((mapping: Record<string, string>, signal) => bulkImportApi.submit(organizationId, categoryId, version.id, file, mapping, signal), job => {
    client.setQueryData([...key, 'job', job.id], job); markSaved(); navigate(`/bulk-imports/jobs/${job.id}`);
  });
  const change = (index: number, target: string) => { form.setValue(`rows.${index}.target`, target, { shouldDirty: true }); form.setValue('confirmed', false); };
  const propertyCount = isObject(version.definition.properties) ? Object.keys(version.definition.properties).length : 0;
  const aiAllowed = headers.length <= 100 && propertyCount + 2 <= 100;
  return <section className="panel section-body"><h2>Column mapping</h2>
    <p>Map both product.identifier and product.name. Only explicitly typed top-level string, number, integer and boolean schema properties can be mapped.</p>
    <p>Unmapped columns are retained as raw string-valued passport fields under their original header names. There is no skip-column operation. Boolean values must be true or false; integer values must be whole numbers.</p>
    <div className="bulk-ai"><h3>Optional AI recommendations</h3><p>Requesting suggestions sends column names and the available preview sample values (up to two per column) through the Backend to its configured AI provider. Review every recommendation before applying it.</p>
      {!aiAllowed && <p>AI suggestions support at most 100 columns and 100 available targets. Manual mapping remains available.</p>}
      <button type="button" className="secondary-button" disabled={!aiAllowed || suggestions.isPending || submit.isPending || uncertain} onClick={() => suggestions.mutate()}>{suggestions.isPending ? 'Requesting suggestions…' : 'Suggest mapping with AI'}</button>
      <ErrorNotice error={suggestions.error} />{suggestions.error && <p>AI is unavailable. Continue with manual mapping below.</p>}
      {suggestions.data && <><h4>Unconfirmed recommendations</h4><ul>{suggestions.data.suggestions.map((suggestion, index) => {
        const sourceIndex = headers.indexOf(suggestion.source); const supported = sourceIndex >= 0 && targets.some(target => target.value === suggestion.target);
        return <li key={index}>{suggestion.source} → {suggestion.target} {supported ? <button type="button" className="secondary-button" disabled={submit.isPending || uncertain} onClick={() => change(sourceIndex, suggestion.target)}>Apply recommendation</button> : <strong>Unsupported recommendation — cannot apply</strong>}</li>;
      })}</ul>{!suggestions.data.suggestions.length && <p>No recommendations returned.</p>}<p>AI left unmapped: {suggestions.data.unmappedHeaders.join(', ') || 'none'}.</p><button type="button" className="secondary-button" onClick={() => suggestions.reset()}>Dismiss recommendations</button></>}
    </div>
    <form onSubmit={event => { void form.handleSubmit(async values => {
      if (locked.current) return; locked.current = true; setBusy(true);
      try { await submit.mutateAsync(Object.fromEntries(values.rows.filter(row => row.target).map(row => [row.source, row.target]))); }
      catch (error) {
        if (error instanceof ApiError && error.status >= 400 && error.status < 500 && error.status !== 408) { locked.current = false; setBusy(false); }
        else setUncertain(true);
      }
    })(event); }}>
      <fieldset disabled={submit.isPending || uncertain}><legend className="sr-only">Confirmed import mapping</legend>
        <div className="table-scroll" tabIndex={0} role="region" aria-label="Column mapping"><table><thead><tr><th scope="col">Source column</th><th scope="col">Target field</th></tr></thead><tbody>{rows.map((row, index) => <tr key={row.source}><th scope="row"><label htmlFor={`mapping-${index}`}>{row.source}</label></th><td><select id={`mapping-${index}`} value={row.target} onChange={event => change(index, event.target.value)}><option value="">Keep original header (raw string)</option>{targets.map(target => <option key={target.value} value={target.value}>{target.value} — {target.type}</option>)}</select></td></tr>)}</tbody></table></div>
        <h3>Mapping review</h3><ul>{rows.map(row => <li key={row.source}>{row.source} → {row.target || `passport field "${row.source}" (raw string)`}</li>)}</ul>
        {problems.length > 0 && <div role="status"><ul>{problems.map(problem => <li key={problem}>{problem}</li>)}</ul></div>}
        <label className="bulk-confirm"><input type="checkbox" {...form.register('confirmed')} /> I reviewed and confirm this mapping.</label>
        {form.formState.errors.confirmed && <p role="alert">{form.formState.errors.confirmed.message}</p>}
        <p>Import creates Products, Passports and Drafts. It does not publish passports. The Backend checks the entire file after accepting the job; duplicate product identifiers or invalid values can fail the job.</p>
        <button className="primary-button" type="submit" disabled={!confirmed || !!problems.length || submit.isPending}>{submit.isPending ? 'Submitting import…' : 'Submit import job'}</button>
      </fieldset>
      <ErrorNotice error={submit.error} />
      {uncertain && <div role="alert"><p>The submission outcome is unknown. The server may have accepted the job. Check a known job ID before resubmitting; a new submission may create a duplicate job.</p><button type="button" className="secondary-button" onClick={() => { if (window.confirm('Submit again only after checking the previous outcome. Allow a new submission?')) { locked.current = false; setUncertain(false); setBusy(false); submit.reset(); } }}>Allow a new submission</button></div>}
    </form>
  </section>;
}
