import { useState } from 'react';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { organizationKeys } from '../organizations/organizationApi';
import type { Organization } from '../organizations/organizationApi';
import { apiClient } from '../shared/api/apiClient';
import { useScopedMutation } from '../shared/useScopedMutation';
import { ErrorNotice } from '../shared/Feedback';
import { usePermissions, useAccess } from './access';
import { useUnsavedChanges } from '../shared/unsavedChangesContext';

export function OrganizationSettingsPage() {
  const { activeOrganization } = useOrganization();
  const { canManage } = usePermissions();
  if (!activeOrganization) return <><h1>Organization settings</h1><p>Select an organization first.</p></>;
  if (!canManage) return <><h1>Organization settings</h1><p>Only OWNER and ADMIN can edit organization metadata.</p></>;
  return <Settings key={activeOrganization.id} organization={activeOrganization} />;
}
function Settings({ organization }: { organization: Organization }) {
  const { user } = useAuth(); const access = useAccess(); const { isOwner } = usePermissions();
  const [name, setName] = useState(organization.name); const [slug, setSlug] = useState(organization.slug);
  const [confirmation, setConfirmation] = useState(''); const [saved, setSaved] = useState(false);
  const [baseline, setBaseline] = useState({ name: organization.name, slug: organization.slug });
  const guard = useUnsavedChanges(name !== baseline.name || slug !== baseline.slug);
  const mutation = useScopedMutation<'save' | 'delete', 'save' | 'delete'>(organizationKeys.list(user!.id), async (action, signal) => {
    if (action === 'save') await apiClient.put(`/api/organizations/${organization.id}`, { name: name.trim(), slug: slug.trim() }, { signal });
    else await apiClient.delete(`/api/organizations/${organization.id}`, { signal });
    return action;
  }, action => {
    setBaseline({ name, slug }); guard.markSaved(); setSaved(true);
    if (action === 'delete') access.refresh();
  });
  return <><div className="page-heading"><p className="breadcrumb">Organization / Settings</p><h1>Organization settings</h1><p>Edit the name and slug for {organization.name}.</p></div>
    <ErrorNotice error={mutation.error} />{saved && <p role="status">Organization updated.</p>}
    <form className="panel section-body compact-form" onSubmit={e => { e.preventDefault(); if (!mutation.isPending) mutation.mutate('save'); }}>
      <label htmlFor="org-name">Name</label><input id="org-name" required maxLength={255} value={name} onChange={e => setName(e.target.value)} disabled={mutation.isPending} />
      <label htmlFor="org-slug">Slug</label><input id="org-slug" required maxLength={100} value={slug} onChange={e => setSlug(e.target.value)} disabled={mutation.isPending} />
      <button className="primary-button" disabled={mutation.isPending || !name.trim() || !slug.trim()}>Save metadata</button>
    </form>
    {isOwner && <section className="panel section-body"><h2>Delete organization</h2><p>This permanently removes the organization and its memberships. Existing products or import jobs may prevent deletion.</p><label htmlFor="delete-org">Type {organization.name} to confirm</label><input id="delete-org" value={confirmation} onChange={e => setConfirmation(e.target.value)} autoComplete="off" /><button className="danger-button" disabled={mutation.isPending || confirmation !== organization.name} onClick={() => { if (window.confirm(`Permanently delete ${organization.name}?`)) mutation.mutate('delete'); }}>Delete organization</button></section>}
  </>;
}
