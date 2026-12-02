import httpClient from './httpClient';

export async function resolveCampaignLinkApi(token) {
  const response = await httpClient.get('/api/public/campaigns/resolve', {
    params: { token },
  });
  return response.data;
}

export async function submitCampaignResponseApi(payload) {
  const response = await httpClient.post('/api/public/campaigns/respond', payload);
  return response.data;
}

export async function unsubscribeApi(token) {
  const response = await httpClient.post('/api/public/unsubscribe', { token });
  return response.data;
}

export async function fetchPublicActiveCampaignsApi() {
  const response = await httpClient.get('/api/public/campaigns');
  return response.data;
}

export async function submitPublicCampaignInquiryApi(campaignCode, payload) {
  const response = await httpClient.post(`/api/public/campaigns/${encodeURIComponent(campaignCode)}/inquire`, payload);
  return response.data;
}
