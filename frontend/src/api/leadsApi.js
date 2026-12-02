import httpClient from './httpClient';

export async function fetchLeadsApi(params = {}) {
  const response = await httpClient.get('/api/leads', { params });
  return response.data;
}

export async function fetchLeadByIdApi(id) {
  const response = await httpClient.get(`/api/leads/${id}`);
  return response.data;
}

export async function updateLeadStatusApi(id, payload) {
  const response = await httpClient.patch(`/api/leads/${id}/status`, payload);
  return response.data;
}

export async function addLeadActivityApi(id, payload) {
  const response = await httpClient.post(`/api/leads/${id}/activities`, payload);
  return response.data;
}

export async function convertLeadApi(id, quoteId) {
  const response = await httpClient.post(`/api/leads/${id}/convert`, { quoteId });
  return response.data;
}
