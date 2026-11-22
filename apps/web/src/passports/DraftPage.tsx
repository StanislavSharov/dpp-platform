import { Link, useNavigate, useParams } from 'react-router';
import { DeleteAction, QueryMessage } from '../catalog/CatalogUI';
import { useClearUnsavedChanges } from '../shared/unsavedChangesContext';
import { passportApi } from './passportApi';
import { useDraft, usePassportScope } from './usePassports';
import { StatusBadge } from './PassportPages';
import { usePassportContext } from './passportRouteContext';
import { EditDraftForm } from './DraftForms';
import { DraftSchemaDetails } from './SchemaSelector';

export function DraftPage() {
  const { passport } = usePassportContext(); const { draftId = '' } = useParams();
  const query = useDraft(passport.id, draftId); const { organizationId, key } = usePassportScope();
  const navigate = useNavigate(); const clearUnsaved = useClearUnsavedChanges();
  return <>
    <p className="breadcrumb"><Link to={`/passports/${passport.id}`}>Back to drafts</Link></p>
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && <div key={draftId}>
      <section className="panel"><div className="panel-heading"><h2>{query.data.title}</h2><StatusBadge status={query.data.status} />
        <DeleteAction name={query.data.title} queryKey={key} permissionNotice="Deleting also discards unsaved changes to this draft. Draft deletion requires OWNER, ADMIN or EDITOR. Permissions are checked by the server." remove={signal => passportApi.deleteDraft(organizationId, passport.id, draftId, signal)} done={() => { clearUnsaved(); navigate(`/passports/${passport.id}`, { replace: true }); }} />
      </div><EditDraftForm draft={query.data} /></section>
      <DraftSchemaDetails id={query.data.schemaVersionId} />
    </div>}
  </>;
}
