import httpClient from './httpClient';

export async function fetchUsersApi(params = {}) {
  const response = await httpClient.get('/api/users', { params });
  return response.data;
}

export async function createUserApi(payload) {
  const response = await httpClient.post('/api/users', payload);
  return response.data;
}

export async function updateUserStatusApi(userId, active) {
  const response = await httpClient.patch(`/api/users/${userId}/status`, { active });
  return response.data;
}
