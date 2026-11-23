import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { organizationApi, organizationKeys } from '../organizations/organizationApi';
import { organizationSchema } from '../shared/forms/schemas';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';
import { accessKey } from '../access/access';

export function OrganizationsPage() {
  const { user } = useAuth();
  const workspace = useOrganization();
  const queryClient = useQueryClient();
  const [created, setCreated] = useState('');
  const form = useForm({ resolver: zodResolver(organizationSchema), defaultValues: { name: '', slug: '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const userId = user!.id;
  const mutation = useMutation({
    mutationFn: organizationApi.create,
    onSuccess: async organization => {
      // Update immediately, then reconcile with the server's membership list.
      queryClient.setQueryData(organizationKeys.list(userId), (old: Awaited<ReturnType<typeof organizationApi.list>> = []) =>
        [...old.filter(org => org.id !== organization.id), organization]);
      await queryClient.invalidateQueries({ queryKey: organizationKeys.list(userId) });
      await queryClient.invalidateQueries({ queryKey: accessKey(userId) });
    },
  });
  const delay = useRetryDelay(mutation.error);
  const queryDelay = useRetryDelay(workspace.error);
  const submit = form.handleSubmit(async values => {
    if (delay) return;
    setCreated('');
    try {
      const organization = await mutation.mutateAsync(values);
      setCreated(`Created ${organization.name}. Select it below to open its workspace.`);
      form.reset();
      guard.markSaved();
    } catch { /* mutation.error is rendered below */ }
  });
  return <>
    <div className="page-heading"><p className="breadcrumb">Workspace / Organizations</p><h1>Organizations</h1><p>Manage the organizations you belong to and choose your active workspace.</p></div>
    <section className="panel" aria-labelledby="organizations-title">
      <div className="panel-heading"><h2 id="organizations-title">Your organizations ({workspace.organizations.length})</h2>
        <button className="secondary-button" onClick={workspace.reload} disabled={workspace.isFetching || queryDelay > 0}>{queryDelay ? `Retry in ${queryDelay}s` : 'Refresh'}</button>
      </div>
      <div className="section-body"><ErrorNotice error={workspace.error} />
        {workspace.isPending ? <p role="status">Loading organizations…</p> : !workspace.error && workspace.organizations.length === 0 ? <p>You do not belong to an organization yet. Create one below to get started.</p> : null}
      </div>
      {!workspace.error && workspace.organizations.length > 0 && <div className="table-scroll"><table>
        <thead><tr><th scope="col">Name</th><th scope="col">Slug</th><th scope="col">Created</th><th scope="col">Workspace</th></tr></thead>
        <tbody>{workspace.organizations.map(org => <tr key={org.id}><td>{org.name}</td><td>{org.slug}</td><td>{new Date(org.createdAt).toLocaleDateString()}</td><td>
          {workspace.activeOrganization?.id === org.id ? <span className="status-label">Active</span> : <button className="secondary-button" aria-label={`Select ${org.name}`} onClick={() => workspace.selectOrganization(org.id)}>Select</button>}
        </td></tr>)}</tbody>
      </table></div>}
    </section>
    <section className="panel create-organization" aria-labelledby="create-organization-title">
      <div className="panel-heading"><h2 id="create-organization-title">Create organization</h2></div>
      <form className="section-body compact-form" onSubmit={submit} noValidate aria-busy={mutation.isPending}>
        <p>You will become the owner of the organization you create.</p>
        <ErrorNotice error={mutation.error} />
        {created && <p className="success-notice" role="status">{created}</p>}
        <div className="form-field"><label htmlFor="organization-name">Organization name</label>
          <input id="organization-name" {...form.register('name')} disabled={mutation.isPending} aria-invalid={!!form.formState.errors.name} aria-describedby="name-error" />
          <p id="name-error" className="field-error">{form.formState.errors.name?.message}</p>
        </div>
        <div className="form-field"><label htmlFor="organization-slug">Slug</label>
          <input id="organization-slug" {...form.register('slug')} disabled={mutation.isPending} aria-invalid={!!form.formState.errors.slug} aria-describedby="slug-error" />
          <p id="slug-error" className="field-error">{form.formState.errors.slug?.message}</p>
        </div>
        <button className="primary-button" disabled={mutation.isPending || delay > 0}>{delay ? `Try again in ${delay}s` : mutation.isPending ? 'Creating…' : 'Create organization'}</button>
      </form>
    </section>
  </>;
}
