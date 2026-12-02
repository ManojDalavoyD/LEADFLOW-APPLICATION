import { ROLES, ROLE_HOME_ROUTES } from '../types/constants';

export const ROLE_NAV_ITEMS = {
  [ROLES.ADMIN]: [
    { to: '/admin', label: 'Admin Dashboard' },
    { to: '/admin/users', label: 'User Management' },
    { to: '/admin/leads', label: 'Leads & Exceptions' },
    { to: '/profile', label: 'Profile & Password' },
  ],
  [ROLES.MARKETING_MANAGER]: [
    { to: '/marketing', label: 'Marketing Dashboard' },
    { to: '/marketing/campaigns', label: 'Campaigns' },
    { to: '/marketing/team', label: 'Team Management' },
    { to: '/marketing/leads', label: 'Leads & Exceptions' },
    { to: '/profile', label: 'Profile & Password' },
  ],
  [ROLES.CAMPAIGN_MANAGER]: [
    { to: '/campaigns', label: 'Campaigns' },
    { to: '/profile', label: 'Profile & Password' },
  ],
  [ROLES.SALES_AGENT]: [
    { to: '/sales', label: 'My Leads' },
    { to: '/profile', label: 'Profile & Password' },
  ],
  [ROLES.UNDERWRITER]: [
    { to: '/underwriting', label: 'Underwriting Queue' },
    { to: '/profile', label: 'Profile & Password' },
  ],
};

export function getHomeRouteForRole(role) {
  return ROLE_HOME_ROUTES[role] || '/';
}
