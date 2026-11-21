import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router';
import { DashboardLayout } from '../layouts/DashboardLayout';
import { PublicLayout } from '../layouts/PublicLayout';
import { DashboardPage } from '../../pages/DashboardPage';
import { LoginPage } from '../../pages/LoginPage';
import { AuthFormPage } from '../../pages/AuthFormPage';
import { VerifyEmailPage } from '../../pages/VerifyEmailPage';
import { OrganizationsPage } from '../../pages/OrganizationsPage';
import { NotFoundPage } from '../../pages/NotFoundPage';
import { PublicPassportPage } from '../../pages/PublicPassportPage';
import { ProtectedRoute, GuestRoute } from './AuthRoutes';
import { OrganizationProvider } from '../../organizations/OrganizationProvider';
import { useAuth } from '../../../auth/hooks/useAuth';

function Workspace() {
  const { user } = useAuth();
  return <OrganizationProvider key={user!.id}><Outlet /></OrganizationProvider>;
}
export function AppRoutes() {
  return <Routes>
    <Route path="/" element={<Navigate to="/dashboard" replace />} />
    <Route element={<PublicLayout />}>
      <Route element={<GuestRoute />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<AuthFormPage key="register" mode="register" />} />
        <Route path="/resend-verification" element={<AuthFormPage key="resend" mode="resend" />} />
      </Route>
      <Route path="/verify-email" element={<VerifyEmailPage />} />
      <Route path="/p/:passportId" element={<PublicPassportPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Route>
    <Route element={<ProtectedRoute />}>
      <Route element={<Workspace />}>
        <Route element={<DashboardLayout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/organizations" element={<OrganizationsPage />} />
        </Route>
      </Route>
    </Route>
  </Routes>;
}
export function AppRouter() {
  return <BrowserRouter><AppRoutes /></BrowserRouter>;
}
