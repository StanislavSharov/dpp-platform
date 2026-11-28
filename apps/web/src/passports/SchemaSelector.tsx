import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Details, QueryMessage } from '../catalog/CatalogUI';
import { passportApi } from './passportApi';
import { usePassportScope } from './usePassports';
import type { PassportSchemaVersion } from './passportTypes';
import { stringifyJson } from '../shared/json';

export function SchemaMetadata({ value }: { value: PassportSchemaVersion }) {
  return <div className="schema-metadata"><Details entries={[
    ['Description', typeof value.definition.description === 'string' ? value.definition.description : 'No description provided.'],
    ['Schema version', `Version ${value.versionNumber}`], ['Version ID', value.id], ['Created', new Date(value.createdAt).toLocaleString()],
  ]} /><details><summary>View schema definition</summary><pre className="passport-json">{stringifyJson(value.definition, 2)}</pre></details></div>;
}
export function SchemaSelector({ categoryId, value, onChange, disabled = false, beforeChange }: { categoryId: string; value: string; onChange: (id: string) => void; disabled?: boolean; beforeChange?: () => boolean }) {
  const { key } = usePassportScope();
  const [schemaId, setSchemaId] = useState('');
  const schemas = useQuery({ queryKey: [...key, 'schemas', categoryId], queryFn: ({ signal }) => passportApi.schemas(categoryId, signal) });
  const versions = useQuery({ queryKey: [...key, 'schema-versions', schemaId], queryFn: ({ signal }) => passportApi.schemaVersions(schemaId, signal), enabled: !!schemaId });
  const selected = versions.data?.find(entry => entry.id === value);
  return <section aria-label="Passport schema selection">
    <QueryMessage pending={schemas.isPending} error={schemas.error} retry={() => { void schemas.refetch(); }} fetching={schemas.isFetching} />
    {schemas.data && !schemas.error && <>
      {!schemas.data.length ? <p>No passport schemas are available for this product category. Contact a system administrator.</p> : <div className="form-field"><label htmlFor="passport-schema">Passport schema</label>
        <select id="passport-schema" value={schemaId} disabled={disabled} onChange={event => { if (beforeChange && !beforeChange()) return; setSchemaId(event.target.value); onChange(''); }}><option value="">Select a schema</option>{schemas.data.map(schema => <option key={schema.id} value={schema.id}>{schema.name} ({schema.code})</option>)}</select>
      </div>}
      {schemaId && <>
        <QueryMessage pending={versions.isPending} error={versions.error} retry={() => { void versions.refetch(); }} fetching={versions.isFetching} />
        {versions.data && !versions.error && <>
          {!versions.data.length ? <p>This schema has no versions available.</p> : <div className="form-field"><label htmlFor="passport-schema-version">Schema version</label><select id="passport-schema-version" value={value} disabled={disabled} onChange={event => { if (!beforeChange || beforeChange()) onChange(event.target.value); }}><option value="">Select a version</option>{versions.data.map(version => <option key={version.id} value={version.id}>Version {version.versionNumber}</option>)}</select></div>}
          {selected && <SchemaMetadata value={selected} />}
        </>}
      </>}
    </>}
  </section>;
}
export function DraftSchemaDetails({ id }: { id: string }) {
  const { key } = usePassportScope();
  const version = useQuery({ queryKey: [...key, 'schema-version', id], queryFn: ({ signal }) => passportApi.schemaVersion(id, signal) });
  const schemaId = version.data?.schemaId ?? '';
  const schema = useQuery({ queryKey: [...key, 'schema', schemaId], queryFn: ({ signal }) => passportApi.schema(schemaId, signal), enabled: !!schemaId });
  return <section className="panel section-body"><h2>Draft schema</h2>
    <QueryMessage pending={version.isPending} error={version.error} retry={() => { void version.refetch(); }} fetching={version.isFetching} />
    {version.data && <>
      <QueryMessage pending={schema.isPending} error={schema.error} retry={() => { void schema.refetch(); }} fetching={schema.isFetching} />
      {schema.data && <p>{schema.data.name} ({schema.data.code})</p>}
      <SchemaMetadata value={version.data} />
    </>}
  </section>;
}
