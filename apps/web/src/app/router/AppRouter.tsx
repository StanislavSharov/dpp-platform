import { Navigate, Outlet, Route, Routes } from 'react-router';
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
import { CatalogGate, ProductListPage, ProductLayout, ProductOverviewPage } from '../../catalog/ProductPages';
import { BatteryPage } from '../../catalog/BatteryPage';
import { BatchLayout, BatchListPage, BatchOverviewPage } from '../../catalog/BatchPages';
import { ItemDetailPage } from '../../catalog/ItemPages';
import { PassportGate, PassportListPage, PassportLayout, PassportDetailsPage, ProductPassportPage } from '../../passports/PassportPages';
import { DraftPage } from '../../passports/DraftPage';
import { UnsavedChangesProvider } from '../../shared/UnsavedChanges';
import { BulkImportGate, BulkImportPage, ImportJobPage } from '../../bulkImport/BulkImportPages';
import { TeamPage } from '../../access/TeamPage';
import { OrganizationSettingsPage } from '../../access/OrganizationSettingsPage';
import { SystemAdminPage } from '../../access/SystemAdminPage';

function Workspace() {
  const { user } = useAuth();
  return <OrganizationProvider key={user!.id}><UnsavedChangesProvider><Outlet /></UnsavedChangesProvider></OrganizationProvider>;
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
          <Route path="/team" element={<TeamPage />} />
          <Route path="/organization-settings" element={<OrganizationSettingsPage />} />
          <Route path="/system-admin" element={<SystemAdminPage />} />
          <Route path="/bulk-imports" element={<BulkImportGate />}>
            <Route index element={<BulkImportPage />} />
            <Route path="jobs/:jobId" element={<ImportJobPage />} />
          </Route>
          <Route path="/passports" element={<PassportGate />}>
            <Route index element={<PassportListPage />} />
            <Route path=":passportId" element={<PassportLayout />}>
              <Route index element={<PassportDetailsPage />} />
              <Route path="drafts/:draftId" element={<DraftPage />} />
            </Route>
          </Route>
          <Route path="/products" element={<CatalogGate />}>
            <Route index element={<ProductListPage />} />
            <Route path=":productId" element={<ProductLayout />}>
              <Route index element={<ProductOverviewPage />} />
              <Route path="battery" element={<BatteryPage />} />
              <Route path="passport" element={<ProductPassportPage />} />
              <Route path="batches" element={<BatchListPage />} />
              <Route path="batches/:batchId" element={<BatchLayout />}>
                <Route index element={<BatchOverviewPage />} />
                <Route path="items/:itemId" element={<ItemDetailPage />} />
              </Route>
            </Route>
          </Route>
        </Route>
      </Route>
    </Route>
  </Routes>;
}
