import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { z } from 'zod';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { organizationKeys } from '../organizations/organizationApi';
import { apiClient, ApiError } from '../shared/api/apiClient';
import { useScopedMutation } from '../shared/useScopedMutation';
import { ErrorNotice } from '../shared/Feedback';
import { QueryMessage } from '../catalog/CatalogUI';
import { roleSchema, useAccess, usePermissions } from './access';
import type { Role } from './access';

const memberSchema = z.object({ id: z.string(), userId: z.string(), organizationId: z.string(), email: z.string(), role: roleSchema, version: z.number() });
type Member = z.infer<typeof memberSchema>;
export function TeamPage() {
  const { activeOrganization } = useOrganization();
  const { canManage, role } = usePermissions();
  if (!activeOrganization) return <><h1>Team</h1><p>Select an organization to view your access.</p></>;
  if (!canManage) return <><h1>Team access</h1><p>Your organization role is {role}. Only OWNER and ADMIN can list and manage members.</p></>;
  return <Team key={activeOrganization.id} organizationId={activeOrganization.id} />;
}
function Team({ organizationId }: { organizationId: string }) {
  const { user } = useAuth(); const access = useAccess(); const { isOwner } = usePermissions();
  const key = [...organizationKeys.scope(user!.id, organizationId), 'team'];
  const path = `/api/memberships/organization/${organizationId}`;
  const query = useQuery({ queryKey: key, queryFn: async ({ signal }) => z.array(memberSchema).parse(await apiClient.get(path, { signal })) });
  const roles: Role[] = isOwner ? ['ADMIN', 'EDITOR', 'VIEWER'] : ['EDITOR', 'VIEWER'];
  const [email, setEmail] = useState(''); const [role, setRole] = useState<Role>('VIEWER');
  const [message, setMessage] = useState('');
  const guard = useUnsavedChanges(!!email || role !== 'VIEWER');
  const mutation = useScopedMutation<string, { kind: 'add' | 'role' | 'remove'; member?: Member; role?: Role }>(key, async (action, signal) => {
    setMessage('');
    if (action.kind === 'add') await apiClient.post(`${path}/by-email`, { email: email.trim(), role }, { signal });
    else if (action.kind === 'role') await apiClient.put(`${path}/${action.member!.id}`, { role: action.role, expectedVersion: action.member!.version }, { signal });
    else await apiClient.delete(`${path}/${action.member!.id}?expectedVersion=${action.member!.version}`, { signal });
    return action.kind;
  }, kind => {
    setMessage('Team updated successfully.');
    if (kind === 'add') { setEmail(''); setRole('VIEWER'); guard.markSaved(); }
  });
  const conflict = mutation.error instanceof ApiError && mutation.error.status === 409;
  const disabled = mutation.isPending || conflict || query.isFetching || !!query.error;
  return <>
    <div className="page-heading"><p className="breadcrumb">Organization / Team</p><h1>Team management</h1><p>{isOwner ? 'You can manage ADMIN, EDITOR and VIEWER memberships.' : 'You can manage EDITOR and VIEWER memberships. ADMIN and OWNER memberships are protected.'} Ownership cannot be changed here.</p></div>
    {message && <p role="status">{message}</p>}<ErrorNotice error={mutation.error} />
    {conflict && <section className="panel section-body" role="alert"><h2>Team changed</h2><p>The membership changed or this account is already a member. Reload before choosing another action.</p><button className="secondary-button" disabled={query.isFetching} onClick={async () => { const result = await query.refetch(); if (!result.error) mutation.reset(); }}>Reload team</button></section>}
    <section className="panel section-body"><h2>Add existing account</h2><p>The person must already have a registered account. No invitation email is sent.</p>
      <form className="compact-form" onSubmit={event => { event.preventDefault(); if (!disabled) mutation.mutate({ kind: 'add' }); }}>
        <label htmlFor="member-email">Email</label><input id="member-email" type="email" required maxLength={254} value={email} disabled={disabled} onChange={e => setEmail(e.target.value)} />
        <label htmlFor="member-role">Role</label><select id="member-role" value={role} disabled={disabled} onChange={e => setRole(e.target.value as Role)}>{roles.map(r => <option key={r}>{r}</option>)}</select>
        <button className="primary-button" disabled={disabled}>Add member</button>
      </form>
    </section>
    <div className="catalog-toolbar"><h2>Members</h2><button className="secondary-button" disabled={query.isFetching} onClick={() => { void query.refetch(); access.refresh(); }}>Refresh access and team</button></div>
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && <section className="panel table-scroll" role="region" aria-label="Organization members" tabIndex={0}>{!query.data.length ? <p className="section-body">No members found. Refresh the team.</p> : <table><thead><tr><th scope="col">Email</th><th scope="col">Role</th><th scope="col">Actions</th></tr></thead><tbody>{query.data.map(member => <tr key={`${member.id}-${member.version}`}><td>{member.email}{member.userId === user?.id && ' (you)'}</td><td>{member.role}</td><td>{roles.includes(member.role) ? <div className="catalog-actions"><label><span className="sr-only">Change role for {member.email}</span><select value={member.role} disabled={disabled} onChange={event => {
      const next = event.target.value as Role;
      if (window.confirm(`Change ${member.email} from ${member.role} to ${next}?`)) mutation.mutate({ kind: 'role', member, role: next });
    }}>{roles.map(r => <option key={r}>{r}</option>)}</select></label><button className="danger-button" disabled={disabled} onClick={() => { if (window.confirm(`Remove ${member.email} from this organization? They will lose organization access.`)) mutation.mutate({ kind: 'remove', member }); }}>Remove</button></div> : 'Protected membership'}</td></tr>)}</tbody></table>}</section>}
  </>;
}
