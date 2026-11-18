import { Link } from 'react-router'

export function DashboardPage() {
  return (
    <section className="dashboard-card">
      <p className="eyebrow">Workspace</p>
      <h1>Dashboard</h1>
      <p>Manage your digital product passports from one place.</p>
      <Link className="text-link" to="/p/test-id">View public passport example</Link>
    </section>
  )
}
