import httpClient from './httpClient';

export async function fetchAdminDashboardApi() {
  const response = await httpClient.get('/api/dashboard/admin');
  return response.data;
}
