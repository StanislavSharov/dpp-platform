import { useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { ConsoleFooter, ConsoleHeader, ConsoleIcon } from '../../shared/ConsoleChrome';
import { useAuth } from '../../../auth/hooks/useAuth';
import { useOrganization } from '../../organizations/useOrganization';
import { useConfirmLeave } from '../../shared/unsavedChangesContext';
import { useAccess, usePermissions } from '../../access/access';
import { QueryMessage } from '../../catalog/CatalogUI';

export function DashboardLayout() {
  const [navigationOpen, setNavigationOpen] = useState(false);
  const { user, logout } = useAuth();
  const workspace = useOrganization();
  const navigate = useNavigate();
  const location = useLocation();
  const confirmLeave = useConfirmLeave();
  const switchRoute = useRef<string | null>(null);
  useEffect(() => {
    if (switchRoute.current) { const route = switchRoute.current; switchRoute.current = null; navigate(route, { replace: true }); }
  }, [workspace.activeOrganization?.id, navigate]);
  const access = useAccess();
  const { role, canManage, canRead } = usePermissions();
  return <div className="application-shell dashboard-shell">
    <a className="skip-link" href="#main-content">Skip to content</a>
    <ConsoleHeader>
      <label className="organization-switcher"><span className="sr-only">Active organization</span>
        <select aria-label="Active organization" value={workspace.activeOrganization?.id ?? ''} disabled={workspace.isPending || !!workspace.error || !workspace.organizations.length} onChange={event => {
          if (!workspace.selectOrganization(event.target.value)) return;
          if (location.pathname === '/products' || location.pathname.startsWith('/products/')) switchRoute.current = '/products';
          if (location.pathname === '/passports' || location.pathname.startsWith('/passports/')) switchRoute.current = '/passports';
          if (location.pathname === '/bulk-imports' || location.pathname.startsWith('/bulk-imports/')) switchRoute.current = '/bulk-imports';
        }}>
          {!workspace.activeOrganization && <option value="">{workspace.isPending ? 'Loading…' : 'No active organization'}</option>}
          {workspace.organizations.map(org => <option key={org.id} value={org.id}>{org.name}</option>)}
        </select>
      </label>
      <span className="account-label">{user?.email}</span>
      {role && <span className="status-label">{role}</span>}
      <button className="header-button" onClick={() => { if (confirmLeave()) void logout().catch(() => undefined); }}>Sign out</button>
      <button className="navigation-toggle" type="button" aria-label="Toggle navigation" aria-expanded={navigationOpen} aria-controls="workspace-navigation" onClick={() => setNavigationOpen(!navigationOpen)}><ConsoleIcon kind="menu" /></button>
    </ConsoleHeader>
    <div className="dashboard-body">
      <aside id="workspace-navigation" className={`dashboard-sidebar${navigationOpen ? ' is-open' : ''}`}>
        <p className="nav-caption">Workspace</p>
        <nav aria-label="Dashboard navigation">
          <NavLink className="dashboard-nav-link" to="/dashboard" end onClick={() => setNavigationOpen(false)}><ConsoleIcon kind="home" />Overview</NavLink>
          <NavLink className="dashboard-nav-link" to="/organizations" onClick={() => setNavigationOpen(false)}><ConsoleIcon />Organizations</NavLink>
          {canRead && <><NavLink className="dashboard-nav-link" to="/products" onClick={() => setNavigationOpen(false)}><ConsoleIcon />Products</NavLink>
          <NavLink className="dashboard-nav-link" to="/passports" onClick={() => setNavigationOpen(false)}><ConsoleIcon kind="document" />Passports</NavLink>
          <NavLink className="dashboard-nav-link" to="/bulk-imports" onClick={() => setNavigationOpen(false)}><ConsoleIcon kind="document" />Bulk import</NavLink></>}
          {canManage && <><NavLink className="dashboard-nav-link" to="/team" onClick={() => setNavigationOpen(false)}>Team</NavLink><NavLink className="dashboard-nav-link" to="/organization-settings" onClick={() => setNavigationOpen(false)}>Organization settings</NavLink></>}
        </nav>
        {access.data?.systemAdmin && !access.pending && !access.error && <><p className="nav-caption">Global administration</p><nav aria-label="System navigation"><NavLink className="dashboard-nav-link" to="/system-admin" onClick={() => setNavigationOpen(false)}>System Admin</NavLink></nav></>}
        <div className="sidebar-note">DPP Console<span>{workspace.activeOrganization?.name ?? 'Organization workspace'}</span></div>
      </aside>
      <main id="main-content" className="dashboard-content" tabIndex={-1}>{access.pending || access.error
        ? <QueryMessage pending={access.pending} error={access.error} retry={access.refresh} />
        : <div key={location.pathname.startsWith('/system-admin') ? `global-${access.data?.systemAdmin}` : `${workspace.activeOrganization?.id}-${role}`}>
          {role === 'VIEWER' && !location.pathname.startsWith('/system-admin') && <p className="catalog-permissions">VIEWER · Read-only organization access. Contact an owner or admin to request changes.</p>}<Outlet />
        </div>}</main>
    </div>
    <ConsoleFooter />
  </div>;
}
