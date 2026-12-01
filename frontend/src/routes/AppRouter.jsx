import { Route, Routes } from 'react-router-dom';
import AppLayout from '../layouts/AppLayout';
import PublicLayout from '../layouts/PublicLayout';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import CampaignsPage from '../pages/campaign-manager/CampaignsPage';
import MarketingTeamPage from '../pages/marketing-manager/MarketingTeamPage';
import CampaignResponsePage from '../pages/public/CampaignResponsePage';
import HomePage from '../pages/public/HomePage';
import LoginPage from '../pages/public/LoginPage';
import NotFoundPage from '../pages/public/NotFoundPage';
import UnsubscribePage from '../pages/public/UnsubscribePage';
import ProfilePage from '../pages/shared/ProfilePage';
import RoleWorkspacePage from '../pages/shared/RoleWorkspacePage';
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
            <Route
              path="/admin"
              element={
                <RoleWorkspacePage
                  heading="Admin Workspace"
                  summary="Manage employee accounts, system configuration, and audit oversight."
                />
              }
            />
            <Route path="/admin/users" element={<AdminUsersPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.MARKETING_MANAGER]} />}>
            <Route
              path="/marketing"
              element={
                <RoleWorkspacePage
                  heading="Marketing Manager Workspace"
                  summary="Review campaign approvals, department teams, and conversion analytics."
                />
              }
            />
            <Route path="/marketing/team" element={<MarketingTeamPage />} />
            <Route path="/marketing/campaigns" element={<CampaignsPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.CAMPAIGN_MANAGER]} />}>
            <Route path="/campaigns" element={<CampaignsPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.SALES_AGENT]} />}>
            <Route
              path="/sales"
              element={
                <RoleWorkspacePage
                  heading="Sales Agent Workspace"
                  summary="Follow up on assigned leads, generate quotes, and record customer conversions."
                />
              }
            />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={[ROLES.UNDERWRITER]} />}>
            <Route
              path="/underwriting"
              element={
                <RoleWorkspacePage
                  heading="Underwriter Workspace"
                  summary="Review pending quotes above approval thresholds and record decisions."
                />
              }
            />
          </Route>
        </Route>
      </Route>

      <Route element={<PublicLayout />}>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
