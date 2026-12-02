import axios from 'axios';

const runtimeApiBaseUrl =
  typeof window !== 'undefined' ? window.__LEADFLOW_CONFIG__?.API_BASE_URL : undefined;

const API_BASE_URL =
  runtimeApiBaseUrl ?? import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

let tokenProvider = () => null;

export function setAuthTokenProvider(provider) {
  tokenProvider = typeof provider === 'function' ? provider : () => null;
}

const httpClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

httpClient.interceptors.request.use((config) => {
  const token = tokenProvider();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export { API_BASE_URL };
export default httpClient;
