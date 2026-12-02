import httpClient from './httpClient';

const ANALYTICS_PATH_BY_ROLE = {
  ADMIN: '/api/analytics/admin',
  MARKETING_MANAGER: '/api/analytics/marketing-manager',
  CAMPAIGN_MANAGER: '/api/analytics/campaign-manager',
  SALES_AGENT: '/api/analytics/sales-agent',
  UNDERWRITER: '/api/analytics/underwriter',
};

export async function fetchRoleAnalyticsApi(role, filters = {}) {
  const path = ANALYTICS_PATH_BY_ROLE[role];
  if (!path) {
    throw new Error('Analytics are not available for this role.');
  }

  const params = Object.fromEntries(
    Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined),
  );
  const response = await httpClient.get(path, { params });
  return response.data;
}
