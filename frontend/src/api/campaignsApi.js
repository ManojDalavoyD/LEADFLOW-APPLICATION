import httpClient from './httpClient';

export async function fetchProductsApi() {
  const response = await httpClient.get('/api/products');
  return response.data;
}

export async function fetchCampaignsApi(params = {}) {
  const response = await httpClient.get('/api/campaigns', { params });
  return response.data;
}

export async function fetchCampaignByIdApi(id) {
  const response = await httpClient.get(`/api/campaigns/${id}`);
  return response.data;
}

export async function createCampaignApi(payload) {
  const response = await httpClient.post('/api/campaigns', payload);
  return response.data;
}

export async function updateCampaignApi(id, payload) {
  const response = await httpClient.put(`/api/campaigns/${id}`, payload);
  return response.data;
}

export async function submitCampaignApi(id) {
  const response = await httpClient.post(`/api/campaigns/${id}/submit`);
  return response.data;
}

export async function approveCampaignApi(id) {
  const response = await httpClient.post(`/api/campaigns/${id}/approve`);
  return response.data;
}

export async function rejectCampaignApi(id, reason) {
  const response = await httpClient.post(`/api/campaigns/${id}/reject`, { reason });
  return response.data;
}

export async function requestCampaignChangesApi(id, reason) {
  const response = await httpClient.post(`/api/campaigns/${id}/request-changes`, { reason });
  return response.data;
}

export async function activateCampaignApi(id) {
  const response = await httpClient.post(`/api/campaigns/${id}/activate`);
  return response.data;
}

export async function cancelCampaignApi(id) {
  const response = await httpClient.post(`/api/campaigns/${id}/cancel`);
  return response.data;
}
