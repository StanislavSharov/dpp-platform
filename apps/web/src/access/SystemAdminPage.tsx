import { useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { useAuth } from '../../auth/hooks/useAuth';
import { apiClient } from '../shared/api/apiClient';
import { useScopedMutation } from '../shared/useScopedMutation';
import { ErrorNotice } from '../shared/Feedback';
import { Details, QueryMessage } from '../catalog/CatalogUI';
import { categorySchema } from '../catalog/catalogTypes';
import { schemaSchema, schemaVersionSchema } from '../passports/passportTypes';
import type { Category } from '../catalog/catalogTypes';
import type { PassportSchema } from '../passports/passportTypes';
import { jsonObject, parseJson, stringifyJson } from '../shared/json';
import { useAccess } from './access';
import { useConfirmLeave, useUnsavedChanges } from '../shared/unsavedChangesContext';

const paths = { categories: '/api/productscategory', schemas: '/api/passport-schemas', versions: '/api/passport-schema-versions' };
const metadataNames = new Set(['categories', 'schemas', 'schema', 'schema-version', 'schema-versions', 'versions', 'system-admin']);
export function SystemAdminPage() {
  const access = useAccess();
  if (!access.data?.systemAdmin || access.pending || access.error) return <><h1>System administration</h1><p>This global area requires database-authorized SYSTEM_ADMIN access.</p></>;
  return <AdminConsole />;
}
function AdminConsole() {
  const confirmLeave = useConfirmLeave();
  const [tab, setTab] = useState<'categories' | 'schemas'>('categories');
  return <div className="system-admin"><div className="page-heading"><p className="breadcrumb">Global administration · SYSTEM_ADMIN</p><h1>System administration</h1><p>Global metadata shared across organizations. This area is separate from organization membership administration.</p></div>
    <nav className="catalog-tabs" aria-label="Global administration"><button className="secondary-button" aria-pressed={tab === 'categories'} onClick={() => { if (tab !== 'categories' && confirmLeave()) setTab('categories'); }}>Product Categories</button><button className="secondary-button" aria-pressed={tab === 'schemas'} onClick={() => { if (tab !== 'schemas' && confirmLeave()) setTab('schemas'); }}>Passport Schemas</button></nav>
    <MetadataPage key={tab} kind={tab} />
  </div>;
}
function useAdminMutation<T>(operation: (values: T, signal: AbortSignal) => Promise<unknown>, done: () => void) {
  const { user } = useAuth(); const client = useQueryClient();
  return useScopedMutation<unknown, T>(['user', user!.id, 'system-admin'], operation, () => {
    done();
    // Metadata is also cached under catalog, passport and bulk-import workspace scopes.
    void client.invalidateQueries({ predicate: query => query.queryKey.some(part => typeof part === 'string' && metadataNames.has(part)) });
  });
}
function MetadataPage({ kind }: { kind: 'categories' | 'schemas' }) {
  const confirmLeave = useConfirmLeave();
  const [metadataOpen, setMetadataOpen] = useState(false);
  const { user } = useAuth();
  const [selected, setSelected] = useState<Category | PassportSchema | null>(null);
  const [creating, setCreating] = useState(false); const [message, setMessage] = useState('');
  const query = useQuery({ queryKey: ['user', user!.id, 'system-admin', kind], queryFn: async ({ signal }) => {
    const data = await apiClient.get(paths[kind], { signal });
    return kind === 'categories' ? z.array(categorySchema).parse(data) : z.array(schemaSchema).parse(data);
  } });
  const remove = useAdminMutation<string>((id, signal) => apiClient.delete(`${paths[kind]}/${id}`, { signal }), () => { setSelected(null); setMessage('Deleted successfully.'); });
  const label = kind === 'categories' ? 'Product Categories' : 'Passport Schemas';
  return <>
    <div className="catalog-toolbar"><h2>{label}</h2><button className="primary-button" disabled={creating} onClick={() => { if (confirmLeave()) { setSelected(null); setCreating(true); setMetadataOpen(true); } }}>Create {kind === 'categories' ? 'category' : 'schema'}</button><button className="secondary-button" disabled={query.isFetching} onClick={() => { void query.refetch(); }}>Refresh</button></div>
    {message && <p role="status">{message}</p>}<ErrorNotice error={remove.error} />
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && <section className="panel table-scroll" aria-label={label} role="region" tabIndex={0}>{!query.data.length ? <p className="section-body">No {label.toLowerCase()} yet.</p> : <table><thead><tr><th scope="col">Name</th><th scope="col">Code</th><th scope="col">Status / category</th><th scope="col">Actions</th></tr></thead><tbody>{query.data.map(item => <tr key={item.id}><td>{item.name}</td><td>{item.code}</td><td>{'active' in item ? (item.active ? 'Active' : 'Inactive') : item.categoryId}</td><td><div className="catalog-actions"><button className="secondary-button" disabled={creating} onClick={() => { if (selected?.id === item.id || confirmLeave()) { setSelected(item); setMetadataOpen(true); } }}>View / edit</button><button className="danger-button" disabled={remove.isPending || creating} onClick={() => { if (confirmLeave() && window.confirm(`Delete ${item.name}? Related resources may prevent deletion. This cannot be undone.`)) remove.mutate(item.id); }}>Delete</button></div></td></tr>)}</tbody></table>}</section>}
    {metadataOpen && (creating || selected) && <MetadataEditor key={selected?.id ?? 'new'} kind={kind} item={selected} close={() => { setMetadataOpen(false); setCreating(false); }} done={() => { setCreating(false); setMetadataOpen(false); setMessage('Metadata saved successfully.'); }} />}
    {kind === 'schemas' && selected && <Versions key={selected.id} schema={selected as PassportSchema} />}
  </>;
}
function MetadataEditor({ kind, item, close, done }: { kind: 'categories' | 'schemas'; item: Category | PassportSchema | null; close: () => void; done: () => void }) {
  const { user } = useAuth(); const [name, setName] = useState(item?.name ?? ''); const [code, setCode] = useState('');
  const [active, setActive] = useState(item && 'active' in item ? item.active : true); const [categoryId, setCategoryId] = useState('');
  const guard = useUnsavedChanges(name !== (item?.name ?? '') || !!code || !!categoryId || (!!item && 'active' in item && active !== item.active));
  const categories = useQuery({ queryKey: ['user', user!.id, 'system-admin', 'categories'], queryFn: async ({ signal }) => z.array(categorySchema).parse(await apiClient.get(paths.categories, { signal })), enabled: kind === 'schemas' && !item });
  const mutation = useAdminMutation<void>((_, signal) => item
    ? apiClient.put(`${paths[kind]}/${item.id}`, kind === 'categories' ? { name: name.trim(), active } : { name: name.trim() }, { signal })
    : apiClient.post(paths[kind], { name: name.trim(), code: code.trim(), ...(kind === 'schemas' ? { categoryId } : {}) }, { signal }), () => { guard.markSaved(); done(); });
  return <section className="panel section-body"><h2>{item ? 'Details and metadata' : `Create ${kind === 'categories' ? 'category' : 'schema'}`}</h2>
    {item && <Details entries={ [['ID', item.id], ['Code', item.code], ['Created', new Date(item.createdAt).toLocaleString()], ...('categoryId' in item ? [['Category ID', item.categoryId] as [string, string]] : [])] } />}
    <form className="compact-form" onSubmit={e => { e.preventDefault(); if (!mutation.isPending) mutation.mutate(); }}>
      <label htmlFor="metadata-name">Name</label><input id="metadata-name" required maxLength={100} value={name} onChange={e => setName(e.target.value)} disabled={mutation.isPending} />
      {!item && <><label htmlFor="metadata-code">Code</label><input id="metadata-code" required maxLength={50} value={code} onChange={e => setCode(e.target.value)} disabled={mutation.isPending} /></>}
      {kind === 'categories' && item && <label><input type="checkbox" checked={active} onChange={e => setActive(e.target.checked)} disabled={mutation.isPending} /> Active</label>}
      {kind === 'schemas' && !item && <><QueryMessage pending={categories.isPending} error={categories.error} retry={() => { void categories.refetch(); }} /><label htmlFor="schema-category">Category</label><select id="schema-category" value={categoryId} required onChange={e => setCategoryId(e.target.value)} disabled={mutation.isPending}><option value="">Select category</option>{categories.data?.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></>}
      <ErrorNotice error={mutation.error} /><div className="catalog-actions"><button className="primary-button" disabled={mutation.isPending || !name.trim() || (!item && !code.trim()) || (kind === 'schemas' && !item && (!categoryId || !!categories.error))}>Save</button><button type="button" className="secondary-button" disabled={mutation.isPending} onClick={() => { if (guard.confirmDiscard()) close(); }}>Close</button></div>
    </form>
  </section>;
}
function Versions({ schema }: { schema: PassportSchema }) {
  const { user } = useAuth(); const [definition, setDefinition] = useState('{\n  "type": "object",\n  "properties": {}\n}');
  const [editing, setEditing] = useState(false); const [error, setError] = useState(''); const [message, setMessage] = useState('');
  const guard = useUnsavedChanges(editing);
  const query = useQuery({ queryKey: ['user', user!.id, 'system-admin', 'versions', schema.id], queryFn: async ({ signal }) => z.array(schemaVersionSchema).parse(await apiClient.get(`${paths.versions}?schemaId=${schema.id}`, { signal, parseResponse: parseJson })) });
  const mutation = useAdminMutation<void>((_, signal) => apiClient.post(paths.versions, { schemaId: schema.id, definition: jsonObject.parse(parseJson(definition)) }, { signal, parseResponse: parseJson, serializeBody: stringifyJson }), () => { guard.markSaved(); setEditing(false); setMessage('New immutable schema version created.'); });
  return <section className="panel section-body"><h2>Versions · {schema.name}</h2><p>Versions are immutable. Creating a new version does not change existing versions or publish passports.</p>
    {message && <p role="status">{message}</p>}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && (query.data.length ? query.data.map(version => <details key={version.id}><summary>Version {version.versionNumber} · {new Date(version.createdAt).toLocaleString()}</summary><p>ID: {version.id}</p><pre className="passport-json" tabIndex={0} aria-label={`JSON Schema version ${version.versionNumber}`}>{stringifyJson(version.definition, 2)}</pre></details>) : <p>No versions yet.</p>)}
    <button className="secondary-button" disabled={editing} onClick={() => setEditing(true)}>Create new version</button>
    {editing && <form className="compact-form" onSubmit={e => {
      e.preventDefault(); setError('');
      try { jsonObject.parse(parseJson(definition)); if (!mutation.isPending) mutation.mutate(); }
      catch (failure) { setError(failure instanceof Error ? failure.message : 'Enter a valid JSON object.'); }
    }}><label htmlFor="schema-definition">JSON Schema definition</label><textarea id="schema-definition" className="draft-json-editor" rows={18} spellCheck={false} autoCapitalize="off" value={definition} onChange={e => setDefinition(e.target.value)} disabled={mutation.isPending} aria-invalid={!!error} aria-describedby="schema-json-help schema-json-error" /><p id="schema-json-help">Enter a JSON object. Exact numeric values are preserved and duplicate keys are rejected. The backend validates the schema.</p><p id="schema-json-error" role={error ? 'alert' : undefined}>{error}</p><ErrorNotice error={mutation.error} />
      <div className="catalog-actions"><button className="primary-button" disabled={mutation.isPending}>Create version</button><button type="button" className="secondary-button" disabled={mutation.isPending} onClick={() => { try { setDefinition(stringifyJson(jsonObject.parse(parseJson(definition)), 2)); setError(''); } catch { setError('Cannot format invalid JSON. Check syntax and duplicate keys.'); } }}>Format JSON</button><button type="button" className="secondary-button" disabled={mutation.isPending} onClick={() => { if (guard.confirmDiscard()) setEditing(false); }}>Cancel</button></div>
    </form>}
  </section>;
}
