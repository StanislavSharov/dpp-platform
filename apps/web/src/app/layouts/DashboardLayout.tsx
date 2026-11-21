import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { ConsoleFooter, ConsoleHeader, ConsoleIcon } from '../../shared/ConsoleChrome'
import { useAuth } from '../../../auth/hooks/useAuth'

export function DashboardLayout() {
  const [navigationOpen, setNavigationOpen] = useState(false)
  const { user } = useAuth()
  return (
    <div className="application-shell dashboard-shell">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <ConsoleHeader>
        <span className="account-label">{user?.email ?? 'Guest workspace'}</span>
        {!user && <Link to="/login">Sign in</Link>}
        <button className="navigation-toggle" type="button" aria-label="Toggle navigation" aria-expanded={navigationOpen} aria-controls="workspace-navigation" onClick={() => setNavigationOpen(!navigationOpen)}><ConsoleIcon kind="menu" /></button>
      </ConsoleHeader>
      <div className="dashboard-body">
        <aside id="workspace-navigation" className={`dashboard-sidebar${navigationOpen ? ' is-open' : ''}`}>
          <p className="nav-caption">Workspace</p>
          <nav aria-label="Dashboard navigation">
            <NavLink className="dashboard-nav-link" to="/dashboard" end onClick={() => setNavigationOpen(false)}><ConsoleIcon kind="home" />Overview</NavLink>
            <NavLink className="dashboard-nav-link" to="/p/test-id"><ConsoleIcon kind="document" />Public passport</NavLink>
          </nav>
          <div className="sidebar-note">DPP Console<span>Workspace overview</span></div>
        </aside>
        <main id="main-content" className="dashboard-content" tabIndex={-1}><Outlet /></main>
      </div>
      <ConsoleFooter />
    </div>
  )
}
