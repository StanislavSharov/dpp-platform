import { Link, Outlet } from 'react-router'

export function DashboardLayout() {
  return (
    <div className="dashboard-shell">
      <aside className="dashboard-sidebar">
        <Link className="brand" to="/dashboard">DPP Platform</Link>
        <nav aria-label="Dashboard navigation">
          <Link className="dashboard-nav-link" to="/dashboard">Overview</Link>
          <Link className="dashboard-nav-link" to="/p/test-id">Public passport</Link>
        </nav>
      </aside>
      <div className="dashboard-main">
        <header className="dashboard-header">Dashboard</header>
        <main className="dashboard-content"><Outlet /></main>
      </div>
    </div>
  )
}
