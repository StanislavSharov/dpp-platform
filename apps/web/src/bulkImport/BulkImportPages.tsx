import { useEffect, useState } from 'react';
import { Link, Outlet, useNavigate, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { useOrganization } from '../organizations/useOrganization';
import { organizationKeys } from '../organizations/organizationApi';
import { catalogApi } from '../catalog/catalogApi';
import { Details, QueryMessage } from '../catalog/CatalogUI';
import { passportApi } from '../passports/passportApi';
import { SchemaSelector } from '../passports/SchemaSelector';
import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { CsvPreview } from './CsvPreview';
import { MappingForm } from './MappingForm';
import { fileProblem } from './bulkImportTypes';
import { useBulkScope, useCsvPreview, useImportJob } from './useBulkImport';
import { usePermissions } from '../access/access';

export function BulkImportGate() {
  const workspace = useOrganization();
  if (workspace.isPending || workspace.error) return <QueryMessage pending={workspace.isPending} error={workspace.error} retry={workspace.reload} fetching={workspace.isFetching} />;
  if (!workspace.activeOrganization) return <><h1>Bulk import</h1><p>Select an organization to import products.</p><Link to="/organizations">Open organizations</Link></>;
  return <div key={workspace.activeOrganization.id} className="catalog-workspace bulk-import-workspace"><p className="breadcrumb">Organization: {workspace.activeOrganization.name}</p><Outlet /><p className="catalog-permissions">Importing requires OWNER, ADMIN or EDITOR. The server checks permissions.</p></div>;
}

function JobLookup() {
  const [id, setId] = useState(''); const [error, setError] = useState(''); const navigate = useNavigate();
  return <form className="panel section-body" onSubmit={event => { event.preventDefault(); if (!z.uuid().safeParse(id.trim()).success) { setError('Enter a valid job ID (UUID).'); return; } navigate(`/bulk-imports/jobs/${id.trim()}`); }}><h2>Reopen an import job</h2><p>Paste a previously returned job ID. The Backend does not provide a job history list.</p><div className="form-field"><label htmlFor="import-job-id">Job ID</label><input id="import-job-id" value={id} onChange={event => { setId(event.target.value); setError(''); }} aria-describedby={error ? 'job-id-error' : undefined} aria-invalid={!!error} /></div>{error && <p id="job-id-error" role="alert">{error}</p>}<button className="secondary-button" type="submit">Open job status</button></form>;
}

export function BulkImportPage() {
  const { canEdit } = usePermissions();
  const [selection, setSelection] = useState<{ file: File; id: string } | null>(null); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  const { markSaved } = useUnsavedChanges(!!selection);
  const choose = (files: File[]) => {
    if (busy || !files.length) return;
    if (files.length !== 1) { setError('Choose one CSV file at a time.'); return; }
    const problem = fileProblem(files[0]); if (problem) { setError(problem); return; }
    if (selection && !window.confirm('Replacing the file clears the preview, schema selection and mapping. Continue?')) return;
    setError(''); setSelection({ file: files[0], id: crypto.randomUUID() });
  };
  if (!canEdit) return <><h1>Import job status</h1><p>Your role permits reading existing job status. Starting an import requires OWNER, ADMIN or EDITOR.</p><JobLookup /></>;
  return <><div className="page-heading"><h1>Bulk CSV import</h1><p>Upload, inspect, map and import products into the active organization.</p></div>
    <section className="panel section-body"><h2>1. Select CSV file</h2><div className="bulk-dropzone" onDragOver={event => event.preventDefault()} onDrop={event => { event.preventDefault(); choose(Array.from(event.dataTransfer.files)); }}><div className="form-field"><label htmlFor="csv-file">Choose a UTF-8 CSV file or drop it here</label><input id="csv-file" type="file" accept=".csv,text/csv" disabled={busy} onChange={event => { choose(Array.from(event.target.files ?? [])); event.target.value = ''; }} /></div></div>{error && <p role="alert">{error}</p>}{selection && <p>Selected file: <strong>{selection.file.name}</strong> ({selection.file.size.toLocaleString()} bytes)</p>}{busy && <p role="status">Submitting. Leaving this page does not cancel a job already accepted by the server.</p>}</section>
    {selection && <UploadWorkflow key={selection.id} file={selection.file} selectionId={selection.id} busy={busy} setBusy={setBusy} markSaved={markSaved} />}
    <JobLookup />
  </>;
}

function UploadWorkflow({ file, selectionId, busy, setBusy, markSaved }: { file: File; selectionId: string; busy: boolean; setBusy: (busy: boolean) => void; markSaved: () => void }) {
  const { headers, preview } = useCsvPreview(file, selectionId); const { key } = useBulkScope();
  const [categoryId, setCategoryId] = useState(''); const [versionId, setVersionId] = useState('');
  const categories = useQuery({ queryKey: [...key, 'categories'], queryFn: ({ signal }) => catalogApi.categories(signal) });
  const version = useQuery({ queryKey: [...key, 'schema-version', versionId], queryFn: ({ signal }) => passportApi.schemaVersion(versionId, signal), enabled: !!versionId });
  const schemaId = version.data?.schemaId ?? '';
  const schema = useQuery({ queryKey: [...key, 'schema', schemaId], queryFn: ({ signal }) => passportApi.schema(schemaId, signal), enabled: !!schemaId });
  const sameHeaders = !!headers.data && !!preview.data && JSON.stringify(headers.data.headers) === JSON.stringify(preview.data.header.headers);
  const valid = sameHeaders && !headers.error && !preview.error && !headers.data?.errors.length && !!preview.data?.rows.length && !preview.data.header.errors.length && !preview.data.errors.length && preview.data.rows.every(row => !row.errors.length);
  return <>
    <QueryMessage pending={headers.isPending} error={headers.error} retry={() => { void headers.refetch(); }} fetching={headers.isFetching} />
    <QueryMessage pending={preview.isPending} error={preview.error} retry={() => { void preview.refetch(); }} fetching={preview.isFetching} />
    <CsvPreview headers={headers.error ? undefined : headers.data} preview={preview.error ? undefined : preview.data} />
    {headers.data && preview.data && !sameHeaders && <p role="alert">Header and preview responses differ. Select the file again before importing.</p>}
    <section className="panel section-body"><h2>2. Category and schema</h2><QueryMessage pending={categories.isPending} error={categories.error} retry={() => { void categories.refetch(); }} fetching={categories.isFetching} />
      {categories.data && !categories.error && <><div className="form-field"><label htmlFor="import-category">Product category</label><select id="import-category" value={categoryId} disabled={busy} onChange={event => { if (versionId && !window.confirm('Changing category clears the schema and mapping. Continue?')) return; setCategoryId(event.target.value); setVersionId(''); }}><option value="">Select a category</option>{categories.data.filter(category => category.active).map(category => <option key={category.id} value={category.id}>{category.name}</option>)}</select></div>{!categories.data.some(category => category.active) && <p>No active product categories are available.</p>}</>}
      {categoryId && <SchemaSelector key={categoryId} categoryId={categoryId} value={versionId} disabled={busy} beforeChange={() => !versionId || window.confirm('Changing schema version clears the current mapping. Continue?')} onChange={setVersionId} />}
      <p>Global schema creation requires SYSTEM_ADMIN. Contact a system administrator if no suitable schema version is available.</p>
      {versionId && <QueryMessage pending={version.isPending || schema.isPending} error={version.error || schema.error} retry={() => { void version.refetch(); if (schemaId) void schema.refetch(); }} fetching={version.isFetching || schema.isFetching} />}
    </section>
    {valid && preview.data && version.data && schema.data?.categoryId === categoryId && !version.error && !schema.error && <MappingForm key={version.data.id} file={file} categoryId={categoryId} version={version.data} preview={preview.data} setBusy={setBusy} markSaved={markSaved} />}
    {!valid && <p>Resolve the preview errors and provide at least one sample data row before mapping and submission.</p>}
  </>;
}

export function ImportJobPage() {
  const { jobId = '' } = useParams();
  if (!z.uuid().safeParse(jobId).success) return <><h1>Invalid job ID</h1><Link to="/bulk-imports">Back to bulk import</Link></>;
  return <JobStatus key={jobId} id={jobId} />;
}
function JobStatus({ id }: { id: string }) {
  const query = useImportJob(id); const job = query.data; const client = useQueryClient(); const { userId, organizationId } = useBulkScope();
  useEffect(() => {
    if (job?.status !== 'COMPLETED') return;
    const scope = organizationKeys.scope(userId, organizationId);
    void client.invalidateQueries({ queryKey: [...scope, 'catalog'] }); void client.invalidateQueries({ queryKey: [...scope, 'passports'] });
  }, [job?.status, client, userId, organizationId]);
  return <><div className="page-heading"><h1>Import job status</h1><p>Job ID: <code>{id}</code></p><p>Keep this URL to reopen the status in this organization.</p></div>
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {job && !query.error && <section className="panel section-body"><h2 aria-live="polite">{job.status}</h2>
      {['QUEUED', 'RUNNING'].includes(job.status) && <p>The job was accepted and is processing. Acceptance is not completion. Status refreshes every three seconds while this page is active. Leaving the page stops polling but does not cancel the job.</p>}
      {job.status === 'COMPLETED' && <p role="status">Import completed. Open Products or Passports to review the created resources and drafts. Passports have not been published.</p>}
      {job.status === 'FAILED' && <p role="alert">Import failed. Failure code: <strong>{job.errorCode ?? 'Not provided by server'}</strong>. Correct the CSV or mapping and start a new submission. Detailed row diagnostics are not provided by the job endpoint.</p>}
      <Details entries={[
        ['Created', new Date(job.createdAt).toLocaleString()], ['Started', job.startedAt ? new Date(job.startedAt).toLocaleString() : 'Not reported'], ['Completed', job.completedAt ? new Date(job.completedAt).toLocaleString() : 'Not reported'],
        ...(job.totalRows !== null ? [['Total rows', String(job.totalRows)] as [string, string]] : []),
        ...(job.totalRows !== null || job.processedRows > 0 ? [['Processed rows', String(job.processedRows)] as [string, string]] : []),
      ]} />{job.totalRows === null && job.processedRows === 0 && <p>The server has not reported meaningful row counts. Percentage progress is unavailable.</p>}
    </section>}
    <nav className="catalog-actions" aria-label="Import destinations"><Link to="/bulk-imports">New import</Link><Link to="/products">Product catalog</Link><Link to="/passports">Passport workspace</Link></nav>
  </>;
}
