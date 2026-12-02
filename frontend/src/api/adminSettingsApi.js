import httpClient from './httpClient';

export async function fetchPublicAppUrlApi() {
  const response = await httpClient.get('/api/admin/settings/public-app-url');
  return response.data;
}

export async function updatePublicAppUrlApi(url) {
  const response = await httpClient.put('/api/admin/settings/public-app-url', { url });
  return response.data;
}
