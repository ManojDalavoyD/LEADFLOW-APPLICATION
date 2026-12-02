import httpClient from './httpClient';

export async function fetchLeadsApi(params = {}) {
  const response = await httpClient.get('/api/leads', { params });
  return response.data;
}

export async function fetchLeadByIdApi(id) {
  const response = await httpClient.get(`/api/leads/${id}`);
  return response.data;
}
