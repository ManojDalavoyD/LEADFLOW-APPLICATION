import httpClient from './httpClient';

export async function createQuoteApi(leadId, payload) {
  const response = await httpClient.post(`/api/leads/${leadId}/quotes`, payload);
  return response.data;
}

export async function fetchLeadQuotesApi(leadId) {
  const response = await httpClient.get(`/api/leads/${leadId}/quotes`);
  return response.data;
}

export async function fetchQuoteByIdApi(quoteId) {
  const response = await httpClient.get(`/api/quotes/${quoteId}`);
  return response.data;
}
