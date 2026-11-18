import { Link, Outlet } from 'react-router'

export function PublicLayout() {
  return (
    <div className="public-shell">
      <header className="public-header">
        <Link className="brand" to="/login">DPP Platform</Link>
      </header>
      <Outlet />
    </div>
  )
}
