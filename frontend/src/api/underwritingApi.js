import httpClient from './httpClient';

export async function fetchUnderwritingQueueApi() {
  const response = await httpClient.get('/api/underwriting/queue');
  return response.data;
}

export async function submitUnderwritingDecisionApi(quoteId, payload) {
  const response = await httpClient.post(`/api/quotes/${quoteId}/underwriting-decision`, payload);
  return response.data;
}
