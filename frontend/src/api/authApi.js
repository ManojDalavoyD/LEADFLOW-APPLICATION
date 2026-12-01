import httpClient from './httpClient';

export async function loginApi(credentials) {
  const response = await httpClient.post('/api/auth/login', credentials);
  return response.data;
}

export async function fetchCurrentUserApi() {
  const response = await httpClient.get('/api/auth/me');
  return response.data;
}

export async function changePasswordApi(payload) {
  const response = await httpClient.post('/api/auth/change-password', payload);
  return response.data;
}
