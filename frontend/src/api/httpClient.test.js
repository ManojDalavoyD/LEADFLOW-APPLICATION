import { describe, it, expect } from 'vitest';
import httpClient, { API_BASE_URL, setAuthTokenProvider } from './httpClient';
import { getErrorMessage } from '../utils/errorFormatter';

describe('httpClient & errorFormatter', () => {
  it('configures default base URL from env fallback', () => {
    expect(API_BASE_URL).toBe('http://localhost:8080');
    expect(httpClient.defaults.baseURL).toBe(API_BASE_URL);
  });

  it('attaches bearer token when token provider returns a token', async () => {
    setAuthTokenProvider(() => 'sample-jwt-token');
    const handler = httpClient.interceptors.request.handlers[0];
    const config = await handler.fulfilled({ headers: {} });
    expect(config.headers.Authorization).toBe('Bearer sample-jwt-token');
    setAuthTokenProvider(null);
  });

  it('extracts API error message safely', () => {
    const apiErr = { response: { data: { message: 'Campaign not found' } } };
    expect(getErrorMessage(apiErr)).toBe('Campaign not found');
    expect(getErrorMessage(null, 'Fallback')).toBe('Fallback');
  });
});
