import httpClient from './httpClient';

export async function fetchAdminDashboardApi() {
  const response = await httpClient.get('/api/dashboard/admin');
  return response.data;
}

export async function fetchMarketingManagerDashboardApi() {
  const response = await httpClient.get('/api/dashboard/marketing-manager');
  return response.data;
}

export async function fetchCampaignManagerDashboardApi() {
  const response = await httpClient.get('/api/dashboard/campaign-manager');
  return response.data;
}

export async function fetchSalesAgentDashboardApi() {
  const response = await httpClient.get('/api/dashboard/sales-agent');
  return response.data;
}

export async function fetchUnderwriterDashboardApi() {
  const response = await httpClient.get('/api/dashboard/underwriter');
  return response.data;
}
