import { Route, Routes } from 'react-router-dom';
import AppLayout from '../layouts/AppLayout';
import PublicLayout from '../layouts/PublicLayout';
import AdminDashboardPage from '../pages/admin/AdminDashboardPage';
import AdminSettingsPage from '../pages/admin/AdminSettingsPage';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import CampaignManagerDashboardPage from '../pages/campaign-manager/CampaignManagerDashboardPage';
import CampaignsPage from '../pages/campaign-manager/CampaignsPage';
import MarketingDashboardPage from '../pages/marketing-manager/MarketingDashboardPage';
import MarketingTeamPage from '../pages/marketing-manager/MarketingTeamPage';
import CampaignResponsePage from '../pages/public/CampaignResponsePage';
import HomePage from '../pages/public/HomePage';
import LoginPage from '../pages/public/LoginPage';
import NotFoundPage from '../pages/public/NotFoundPage';
import UnsubscribePage from '../pages/public/UnsubscribePage';
import LeadsPage from '../pages/sales-agent/LeadsPage';
import AnalyticsPage from '../pages/shared/AnalyticsPage';
import ProfilePage from '../pages/shared/ProfilePage';
import RoleWorkspacePage from '../pages/shared/RoleWorkspacePage';
import UnderwritingQueuePage from '../pages/underwriter/UnderwritingQueuePage';
import { ROLES } from '../types/constants';
import ProtectedRoute from './ProtectedRoute';

export default function AppRouter() {
  return (
    <Routes>
      <Route element={<PublicLayout />}>
        <Route path="/" element={<HomePage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/c/:campaignCode" element={<CampaignResponsePage />} />
        <Route path="/unsubscribe" element={<UnsubscribePage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route path="/profile" element={<ProfilePage />} />

          <Route element={<ProtectedRoute allowedRoles={[ROLES.ADMIN]} />}>
            <Route path="/admin" element={<AdminDashboardPage />} />
            <Route path="/admin/analytics" element={<AnalyticsPage role={ROLES.ADMIN} />} />
            <Route path="/admin/users" element={<AdminUsersPage />} />
            <Route path="/admin/settings" element={<AdminSettingsPage />} />
            <Route path="/admin/leads" element={<LeadsPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.MARKETING_MANAGER]} />}>
            <Route path="/marketing" element={<MarketingDashboardPage />} />
            <Route path="/marketing/analytics" element={<AnalyticsPage role={ROLES.MARKETING_MANAGER} />} />
            <Route path="/marketing/team" element={<MarketingTeamPage />} />
            <Route path="/marketing/campaigns" element={<CampaignsPage />} />
            <Route path="/marketing/leads" element={<LeadsPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.CAMPAIGN_MANAGER]} />}>
            <Route path="/campaigns" element={<CampaignsPage />} />
            <Route path="/campaigns/analytics" element={<AnalyticsPage role={ROLES.CAMPAIGN_MANAGER} />} />
            <Route path="/campaigns/dashboard" element={<CampaignManagerDashboardPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.SALES_AGENT]} />}>
            <Route path="/sales" element={<LeadsPage />} />
            <Route path="/sales/analytics" element={<AnalyticsPage role={ROLES.SALES_AGENT} />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.UNDERWRITER]} />}>
            <Route path="/underwriting" element={<UnderwritingQueuePage />} />
            <Route path="/underwriting/analytics" element={<AnalyticsPage role={ROLES.UNDERWRITER} />} />
          </Route>
        </Route>
      </Route>

      <Route element={<PublicLayout />}>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
