import { Link, Outlet, useMatch } from 'react-router'
import { ConsoleFooter, ConsoleHeader } from '../../shared/ConsoleChrome'

export function PublicLayout() {
  const isLoginPage = useMatch('/login') !== null
  return (
    <div className={isLoginPage ? 'login-frame' : undefined}>
    <div className="application-shell public-shell">
      <ConsoleHeader><Link to="/dashboard">Console overview</Link></ConsoleHeader>
      <Outlet />
      <ConsoleFooter />
    </div>
    </div>
  )
}

