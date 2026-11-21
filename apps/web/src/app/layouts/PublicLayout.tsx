import { Link, Outlet } from 'react-router';
import { ConsoleFooter, ConsoleHeader } from '../../shared/ConsoleChrome';

export function PublicLayout() {
  return <div className="application-shell public-shell">
    <ConsoleHeader><Link to="/dashboard">Console overview</Link></ConsoleHeader>
    <Outlet />
    <ConsoleFooter />
  </div>;
}
