import { Link } from 'react-router';
import { useAuth } from '../../auth/hooks/useAuth';
import { useOrganization } from '../organizations/useOrganization';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';
import { usePermissions, useAccess } from '../access/access';

export function DashboardPage() {
  const { role, canManage, canRead } = usePermissions(); const access = useAccess();
  const { user } = useAuth();
  const workspace = useOrganization();
  const delay = useRetryDelay(workspace.error);
  const organization = workspace.activeOrganization;
  return <>
    <div className="page-heading"><p className="breadcrumb">Workspace / Overview</p><h1>Console home</h1><p>Your account and active organization workspace.</p></div>
    <ErrorNotice error={workspace.error} />
    {workspace.error && <button className="secondary-button" disabled={workspace.isFetching || delay > 0} onClick={workspace.reload}>{delay ? `Retry in ${delay}s` : 'Retry organizations'}</button>}
    <div className="catalog-toolbar">{canRead && <Link className="secondary-button" to="/products">Open product catalog</Link>}{canManage && <><Link to="/team">Manage team</Link><Link to="/organization-settings">Organization settings</Link></>}{access.data?.systemAdmin && <Link to="/system-admin">Global System Admin</Link>}</div>
    {role && <p>Your organization role: <strong>{role}</strong></p>}
    <div className="dashboard-grid">
      <section className="panel" aria-labelledby="account-title">
        <div className="panel-heading"><h2 id="account-title">Your account</h2><span className="status-label">Signed in</span></div>
        <dl className="detail-list"><div><dt>Email</dt><dd>{user?.email}</dd></div><div><dt>Name</dt><dd>{[user?.firstName, user?.lastName].filter(Boolean).join(' ') || 'Not provided'}</dd></div></dl>
      </section>
      <section className="panel" aria-labelledby="organization-title">
        <div className="panel-heading"><h2 id="organization-title">Active organization</h2><Link to="/organizations">Manage</Link></div>
        {workspace.isPending ? <p className="section-body" role="status">Loading organizations…</p> : organization ?
          <dl className="detail-list"><div><dt>Name</dt><dd>{organization.name}</dd></div><div><dt>Slug</dt><dd>{organization.slug}</dd></div><div><dt>Your organizations</dt><dd>{workspace.organizations.length}</dd></div></dl> :
          <div className="section-body"><p>{workspace.error ? 'Organization information is unavailable.' : 'No organization selected. Create an organization to start your workspace.'}</p><Link to="/organizations">Open organizations</Link></div>}
      </section>
    </div>
  </>;
}
