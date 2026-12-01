import httpClient from './httpClient';

export async function fetchBackendHealth() {
  const response = await httpClient.get('/actuator/health');
  return response.data;
}
