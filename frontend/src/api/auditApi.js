import httpClient from './httpClient';

export async function fetchAuditLogsApi(params = {}) {
  const response = await httpClient.get('/api/audit-logs', { params });
  return response.data;
}
