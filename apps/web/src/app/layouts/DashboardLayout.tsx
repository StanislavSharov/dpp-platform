import { useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { ConsoleFooter, ConsoleHeader, ConsoleIcon } from '../../shared/ConsoleChrome';
import { useAuth } from '../../../auth/hooks/useAuth';
import { useOrganization } from '../../organizations/useOrganization';

export function DashboardLayout() {
  const [navigationOpen, setNavigationOpen] = useState(false);
  const { user, logout } = useAuth();
  const workspace = useOrganization();
  const navigate = useNavigate();
  const location = useLocation();
  return <div className="application-shell dashboard-shell">
    <a className="skip-link" href="#main-content">Skip to content</a>
    <ConsoleHeader>
      <label className="organization-switcher"><span className="sr-only">Active organization</span>
        <select aria-label="Active organization" value={workspace.activeOrganization?.id ?? ''} disabled={workspace.isPending || !!workspace.error || !workspace.organizations.length} onChange={event => {
          workspace.selectOrganization(event.target.value);
          if (location.pathname === '/products' || location.pathname.startsWith('/products/')) navigate('/products', { replace: true });
        }}>
          {!workspace.activeOrganization && <option value="">{workspace.isPending ? 'Loading…' : 'No active organization'}</option>}
          {workspace.organizations.map(org => <option key={org.id} value={org.id}>{org.name}</option>)}
        </select>
      </label>
      <span className="account-label">{user?.email}</span>
      <button className="header-button" onClick={() => { void logout().catch(() => undefined); }}>Sign out</button>
      <button className="navigation-toggle" type="button" aria-label="Toggle navigation" aria-expanded={navigationOpen} aria-controls="workspace-navigation" onClick={() => setNavigationOpen(!navigationOpen)}><ConsoleIcon kind="menu" /></button>
    </ConsoleHeader>
    <div className="dashboard-body">
      <aside id="workspace-navigation" className={`dashboard-sidebar${navigationOpen ? ' is-open' : ''}`}>
        <p className="nav-caption">Workspace</p>
        <nav aria-label="Dashboard navigation">
          <NavLink className="dashboard-nav-link" to="/dashboard" end onClick={() => setNavigationOpen(false)}><ConsoleIcon kind="home" />Overview</NavLink>
          <NavLink className="dashboard-nav-link" to="/organizations" onClick={() => setNavigationOpen(false)}><ConsoleIcon />Organizations</NavLink>
          <NavLink className="dashboard-nav-link" to="/products" onClick={() => setNavigationOpen(false)}><ConsoleIcon />Products</NavLink>
        </nav>
        <div className="sidebar-note">DPP Console<span>{workspace.activeOrganization?.name ?? 'Organization workspace'}</span></div>
      </aside>
      <main id="main-content" className="dashboard-content" tabIndex={-1}><Outlet /></main>
    </div>
    <ConsoleFooter />
  </div>;
}
