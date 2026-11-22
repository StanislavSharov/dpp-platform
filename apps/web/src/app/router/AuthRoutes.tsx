import { Navigate, Outlet, useLocation, useNavigate } from 'react-router';
import { useEffect } from 'react';
import { useAuth } from '../../../auth/hooks/useAuth';
import { ErrorNotice } from '../../shared/Feedback';
import { useRetryDelay } from '../../shared/useRetryDelay';
import { ConsoleHeader, ConsoleFooter } from '../../shared/ConsoleChrome';

export function SessionStatus() {
  const { status, error, restore, logout, dismissRestoreError } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const delay = useRetryDelay(error);
  const logoutFailed = status === 'logout-error';
  return <main className="public-page">
    <section className="page-card">
      <h1>{logoutFailed ? 'Sign-out incomplete' : status === 'error' ? 'Cannot restore your session' : 'Please wait'}</h1>
      {(status === 'loading' || status === 'signing-out') && <p role="status">{status === 'signing-out' ? 'Revoking your session…' : 'Restoring your session…'}</p>}
      <ErrorNotice error={error} />
      {status === 'error' && <p>You can retry restoring your session or sign in again.</p>}
      {logoutFailed && <p>Your local session is cleared, but server revocation could not be confirmed. Retry to finish signing out.</p>}
      {(status === 'error' || logoutFailed) && <button className="primary-button" disabled={delay > 0} onClick={() => { void (logoutFailed ? logout() : restore()).catch(() => undefined); }}>{delay ? `Retry in ${delay}s` : 'Retry'}</button>}
      {status === 'error' && <button className="secondary-button" onClick={() => {
        dismissRestoreError();
        navigate('/login', { replace: true, state: location.pathname === '/login' ? location.state : { from: location.pathname + location.search } });
      }}>Go to sign in</button>}
    </section>
  </main>;
}

export function ProtectedRoute() {
  const auth = useAuth();
  const { status, restore } = auth;
  useEffect(() => { if (status === 'loading') void restore(); }, [status, restore]);
  const location = useLocation();
  if (auth.status === 'anonymous') return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (!auth.isAuthenticated) return <div className="application-shell"><ConsoleHeader /><SessionStatus /><ConsoleFooter /></div>;
  return <Outlet />;
}

export function GuestRoute() {
  const auth = useAuth();
  const { status, restore } = auth;
  useEffect(() => { if (status === 'loading') void restore(); }, [status, restore]);
  if (auth.isAuthenticated) return <Navigate to="/dashboard" replace />;
  if (auth.status !== 'anonymous') return <SessionStatus />;
  return <Outlet />;
}
