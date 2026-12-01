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
