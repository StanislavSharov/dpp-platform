import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { DeleteAction, QueryMessage } from '../catalog/CatalogUI';
import { useClearUnsavedChanges } from '../shared/unsavedChangesContext';
import { passportApi } from './passportApi';
import { useDraft, usePassportScope } from './usePassports';
import { StatusBadge } from './PassportPages';
import { usePassportContext } from './passportRouteContext';
import { EditDraftForm } from './DraftForms';
import { DraftSchemaDetails } from './SchemaSelector';
import { usePermissions } from '../access/access';
import { stringifyJson } from '../shared/json';

export function DraftPage() {
  const { draftId = '' } = useParams();
  return <DraftContent key={draftId} draftId={draftId} />;
}

export function DraftContent({ draftId, embedded = false }: { draftId: string; embedded?: boolean }) {
  const { canEdit } = usePermissions();
  const { passport } = usePassportContext();
  const query = useDraft(passport.id, draftId); const { organizationId, key } = usePassportScope();
  const navigate = useNavigate(); const [editorId] = useState(() => Symbol('draft')); const clearUnsaved = useClearUnsavedChanges(editorId);
  return <>
    {!embedded && <p className="breadcrumb"><Link to={`/passports/${passport.id}`}>Back to passport</Link></p>}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && <div key={draftId}>
      <section className="panel"><div className="panel-heading"><h2>{query.data.title}</h2><StatusBadge status={query.data.status} />
        {canEdit && <DeleteAction name={query.data.title} queryKey={key} permissionNotice="Deleting also discards unsaved changes to this draft. Draft deletion requires OWNER, ADMIN or EDITOR. Permissions are checked by the server." remove={signal => passportApi.deleteDraft(organizationId, passport.id, draftId, signal)} done={() => { clearUnsaved(); navigate(`/passports/${passport.id}`, { replace: true }); }} />}
      </div>{canEdit ? <EditDraftForm draft={query.data} owner={editorId} /> : <div className="section-body"><p>Read-only draft · Revision {query.data.version}</p><pre className="passport-json">{stringifyJson(query.data.data, 2)}</pre></div>}</section>
      <DraftSchemaDetails id={query.data.schemaVersionId} />
    </div>}
  </>;
}
