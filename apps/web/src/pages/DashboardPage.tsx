import { Link } from 'react-router'
import { useAuth } from '../../auth/hooks/useAuth'
import { ConsoleIcon } from '../shared/ConsoleChrome'

export function DashboardPage() {
  const { user, isAuthenticated } = useAuth()
  return (
    <>
      <div className="page-heading">
        <p className="breadcrumb">Workspace / Overview</p>
        <h1>Console home</h1>
        <p>Access your digital product passport workspace and public passport pages.</p>
      </div>
      <div className="dashboard-grid">
        <section className="panel" aria-labelledby="workspace-title">
          <div className="panel-heading"><h2 id="workspace-title">Workspace</h2><span className="subtle-label">DPP Console</span></div>
          <div className="resource-list">
            <Link to="/dashboard"><ConsoleIcon kind="home" /><span>Overview<small>Your workspace at a glance</small></span></Link>
            <Link to="/p/test-id"><ConsoleIcon kind="document" /><span>Public passport<small>Open the example passport page</small></span></Link>
          </div>
        </section>
        <section className="panel" aria-labelledby="session-title">
          <div className="panel-heading"><h2 id="session-title">Your session</h2><span className="status-label">{isAuthenticated ? 'Signed in' : 'Guest'}</span></div>
          <dl className="detail-list">
            <div><dt>Account</dt><dd>{user?.email ?? 'Not signed in'}</dd></div>
            <div><dt>Name</dt><dd>{[user?.firstName, user?.lastName].filter(Boolean).join(' ') || '—'}</dd></div>
          </dl>
        </section>
        <section className="panel" aria-labelledby="passport-title">
          <div className="panel-heading"><h2 id="passport-title">Public passport reference</h2></div>
          <div className="table-scroll" role="region" aria-label="Example passport" tabIndex={0}>
            <table><thead><tr><th scope="col">Passport ID</th><th scope="col">Type</th><th scope="col">Access</th></tr></thead><tbody><tr><td><Link to="/p/test-id">test-id</Link></td><td>Example</td><td>Public</td></tr></tbody></table>
          </div>
          <p className="panel-note">Example route for previewing the public passport page.</p>
        </section>
        <section className="panel" aria-labelledby="actions-title">
          <div className="panel-heading"><h2 id="actions-title">Quick access</h2></div>
          <div className="resource-list">
            <Link to="/p/test-id"><ConsoleIcon kind="document" /><span>View public passport<small>Inspect the existing passport example</small></span></Link>
            <Link to="/login"><ConsoleIcon /><span>Sign in page<small>Open the account entry page</small></span></Link>
          </div>
        </section>
      </div>
    </>
  )
}
