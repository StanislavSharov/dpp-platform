import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { apiClient } from '../shared/api/apiClient';
import { ErrorNotice } from '../shared/Feedback';
import { isObject, jsonObject, parseJson, stringifyJson } from '../shared/json';
import type { JsonObject } from '../shared/json';
import { catalogApi } from '../catalog/catalogApi';
import type { Product } from '../catalog/catalogTypes';
import { QueryMessage } from '../catalog/CatalogUI';
import { bulkImportApi } from '../bulkImport/bulkImportApi';
import { fileProblem, mappingTargets, sampleColumns } from '../bulkImport/bulkImportTypes';
import type { CsvReadResult } from '../bulkImport/bulkImportTypes';
import { CsvPreview } from '../bulkImport/CsvPreview';
import { usePassportMutation, usePassportScope } from './usePassports';
import { productPrefill } from './creationData';

export function ProductSource({ product, schema, apply }: { product: Product; schema: JsonObject; apply: (value: JsonObject) => void }) {
  const { organizationId, key } = usePassportScope();
  const records = useQuery({ queryKey: [...key, 'prefill', product.id], queryFn: ({ signal }) => catalogApi.batteryData(organizationId, product.id, signal) });
  const [recordId, setRecordId] = useState('');
  const battery = records.data?.length === 1 ? records.data[0] : records.data?.find(row => row.id === recordId);
  const values = productPrefill(schema, product, battery);
  return <section><h3>Review existing Product Data</h3>
    <p>Only matching named fields with compatible types are offered. Existing edits are kept. Manufacturer and model are not inferred from the product name.</p>
    <QueryMessage pending={records.isPending} error={records.error} fetching={records.isFetching} retry={() => { void records.refetch(); }} />
    {(records.data?.length ?? 0) > 1 && <label>Battery record<select value={recordId} onChange={event => setRecordId(event.target.value)}><option value="">Select a record</option>{records.data?.map(row => <option key={row.id} value={row.id}>{row.chemistry} · {row.capacityAh} Ah · {row.id}</option>)}</select></label>}
    <dl>{Object.entries(values).map(([name, value]) => <div key={name}><dt>{name}</dt><dd>{String(value)}</dd></div>)}</dl>
    {!Object.keys(values).length && <p>No compatible fields are available. You can fill in the form manually.</p>}
    <button type="button" className="secondary-button" disabled={!records.isSuccess || !Object.keys(values).length} onClick={() => apply(values)}>Confirm prefill into empty fields</button>
  </section>;
}

export function CsvSource({ product, schemaVersionId, schema, apply }: { product: Product; schemaVersionId: string; schema: JsonObject; apply: (value: JsonObject) => void }) {
  const { organizationId } = usePassportScope();
  const [file, setFile] = useState<File>();
  const [preview, setPreview] = useState<CsvReadResult>();
  const [mapping, setMapping] = useState<Record<string, string>>({});
  const [problem, setProblem] = useState<string | null>(null);
  const [result, setResult] = useState<JsonObject>();
  const targets = mappingTargets(schema).filter(target => target.value.startsWith('passport.'));
  const upload = usePassportMutation((selected: File, signal) => bulkImportApi.preview(organizationId, selected, signal), value => {
    setPreview(value); setMapping(Object.fromEntries(value.header.headers.map(header => [header, ''])));
  });
  const suggest = usePassportMutation((_: void, signal) => bulkImportApi.suggest({ organizationId, categoryId: product.categoryId, schemaVersionId, columns: sampleColumns(preview!) }, signal));
  const convert = usePassportMutation(async (_: void, signal) => {
    const body = new FormData(); body.append('file', file!);
    body.append('mapping', new Blob([JSON.stringify(mapping)], { type: 'application/json' }), 'mapping.json');
    return jsonObject.parse(await apiClient.post(`/api/bulk-imports/single-preview?${new URLSearchParams({ organizationId, categoryId: product.categoryId, schemaVersionId })}`, body, { signal, parseResponse: parseJson }));
  }, setResult);
  const busy = upload.isPending || suggest.isPending || convert.isPending;
  const valid = preview && !preview.errors.length && !preview.header.errors.length && preview.rows.length === 1 && !preview.rows[0].errors.length;
  return <section><h3>Import one product’s CSV</h3><p>Upload a UTF-8 CSV with headers and exactly one data row. This will populate this product’s draft.</p>
    <input type="file" accept=".csv,text/csv" aria-label="Passport CSV file" disabled={busy} onChange={event => {
      const selected = event.target.files?.[0]; setFile(selected); setPreview(undefined); setResult(undefined); suggest.reset(); convert.reset(); upload.reset();
      const error = selected ? fileProblem(selected) : null; setProblem(error);
      if (selected && !error) upload.mutate(selected);
    }} />
    {busy && <p role="status">Preparing data…</p>}{problem && <p role="alert">{problem}</p>}
    <ErrorNotice error={upload.error ?? suggest.error ?? convert.error} />
    {preview && <CsvPreview preview={preview} />}
    {preview && !valid && <p role="alert">Choose a valid CSV containing exactly one data row.</p>}
    {valid && <>
      <p>Map columns manually, or request AI suggestions. Unmapped columns retain their original names and values as additional data.</p>
      <button type="button" className="secondary-button" disabled={busy} onClick={() => suggest.mutate()}>Suggest mappings with AI</button>
      <p className="field-help">Requesting suggestions sends these headers and sample values to the configured AI mapping service.</p>
      {suggest.data && <section><h4>Suggested mappings — review before applying</h4><ul>{suggest.data.suggestions.map((entry, index) => <li key={index}>{entry.source} → {entry.target}{!targets.some(target => target.value === entry.target) && ' (not available for this passport; left unmapped)'}</li>)}</ul>
        <button type="button" className="secondary-button" disabled={busy} onClick={() => {
          setMapping(Object.fromEntries(preview.header.headers.map(header => [header, suggest.data!.suggestions.find(entry => entry.source === header && targets.some(target => target.value === entry.target))?.target ?? '']))); setResult(undefined); suggest.reset();
        }}>Use reviewed suggestions</button>
      </section>}
      {preview.header.headers.map(header => <div className="form-field" key={header}><label>{header}<select disabled={busy} value={mapping[header] ?? ''} onChange={event => { setMapping({ ...mapping, [header]: event.target.value }); setResult(undefined); }}><option value="">Additional data: {header}</option>{targets.map(target => <option key={target.value} value={target.value}>{target.value.slice(9)} ({target.type})</option>)}</select></label></div>)}
      <p>Unmapped columns: {preview.header.headers.filter(header => !mapping[header]).join(', ') || 'None'}</p>
      <button type="button" className="secondary-button" disabled={busy} onClick={() => { setResult(undefined); convert.mutate(); }}>Review mapped data</button>
      {result && isObject(result) && <><pre className="passport-json">{stringifyJson(result, 2)}</pre><button type="button" className="secondary-button" disabled={busy} onClick={() => apply(result)}>Confirm import into empty fields</button><p>Existing edits are kept. Review and edit all fields in the next step before creating the draft.</p></>}
    </>}
  </section>;
}
