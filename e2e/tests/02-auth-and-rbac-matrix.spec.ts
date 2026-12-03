import { expect, test } from '@playwright/test';
import { ENV, USERS, getAuthToken, loginAs, logout } from '../src/helpers';

test.describe('Authentication & RBAC Security Matrix (UI + API)', () => {
  const roleCredentials = [
    { role: 'ADMIN', email: USERS.admin, password: USERS.adminPassword, homeUrl: /\/admin/ },
    {
      role: 'MARKETING_MANAGER',
      email: USERS.marketingManager,
      password: ENV.demoPassword,
      homeUrl: /\/marketing/,
    },
    {
      role: 'CAMPAIGN_MANAGER',
      email: USERS.campaignManager1,
      password: ENV.demoPassword,
      homeUrl: /\/campaigns/,
    },
    { role: 'SALES_AGENT', email: USERS.agent1, password: ENV.demoPassword, homeUrl: /\/sales/ },
    {
      role: 'UNDERWRITER',
      email: USERS.underwriter,
      password: ENV.demoPassword,
      homeUrl: /\/underwriting/,
    },
  ] as const;

  for (const creds of roleCredentials) {
    test(`UI Login & Logout works for ${creds.role}`, async ({ page }) => {
      await loginAs(page, creds.email, creds.password);
      await expect(page).toHaveURL(creds.homeUrl);
      await logout(page);
    });

    test(`API /auth/me returns ${creds.role} profile`, async ({ request }) => {
      const token = await getAuthToken(request, creds.email, creds.password);
      const res = await request.get(`${ENV.apiBaseUrl}/auth/me`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.role).toBe(creds.role);
      expect(body.email.toLowerCase()).toBe(creds.email.toLowerCase());
    });
  }

  test('UI Login shows error on invalid password', async ({ page }) => {
    await page.goto('/login');
    await page.locator('#email').fill(USERS.admin);
    await page.locator('#password').fill('WrongPassword!999');
    await page.getByRole('button', { name: 'Sign In' }).click();
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('alert')).toBeVisible();
  });

  test('API /auth/login rejects invalid credentials with 401', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/auth/login`, {
      data: { email: USERS.admin, password: 'WrongPassword!999' },
    });
    expect(res.status()).toBe(401);
  });

  test('API /auth/login rejects blank body with 400', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/auth/login`, {
      data: { email: '', password: '' },
    });
    expect(res.status()).toBe(400);
  });

  const protectedEndpoints = [
    '/users',
    '/pricing/thresholds',
    '/admin/settings/public-app-url',
    '/audit-logs',
    '/campaigns',
    '/leads',
    '/underwriting/queue',
    '/analytics/admin',
    '/analytics/marketing-manager',
    '/analytics/campaign-manager',
    '/analytics/sales-agent',
    '/analytics/underwriter',
  ];

  for (const endpoint of protectedEndpoints) {
    test(`Unauthenticated GET ${endpoint} returns 401`, async ({ request }) => {
      const res = await request.get(`${ENV.apiBaseUrl}${endpoint}`);
      expect(res.status()).toBe(401);
    });
  }

  const forbiddenMatrix: Array<{
    role: string;
    email: string;
    password?: string;
    endpoint: string;
  }> = [
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/users' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/users' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/users' },
    { role: 'MARKETING_MANAGER', email: USERS.marketingManager, endpoint: '/audit-logs' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/audit-logs' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/audit-logs' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/audit-logs' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/campaigns' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/campaigns' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/underwriting/queue' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/underwriting/queue' },
    { role: 'MARKETING_MANAGER', email: USERS.marketingManager, endpoint: '/underwriting/queue' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/admin/settings/public-app-url' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/admin/settings/public-app-url' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/admin/settings/public-app-url' },
    { role: 'MARKETING_MANAGER', email: USERS.marketingManager, endpoint: '/analytics/admin' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/analytics/admin' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/analytics/admin' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/analytics/admin' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/analytics/marketing-manager' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/analytics/marketing-manager' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/analytics/campaign-manager' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/analytics/campaign-manager' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/analytics/sales-agent' },
    { role: 'UNDERWRITER', email: USERS.underwriter, endpoint: '/analytics/sales-agent' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, endpoint: '/analytics/underwriter' },
    { role: 'SALES_AGENT', email: USERS.agent1, endpoint: '/analytics/underwriter' },
  ];

  for (const row of forbiddenMatrix) {
    test(`RBAC: ${row.role} is forbidden (403) on GET ${row.endpoint}`, async ({ request }) => {
      const token = await getAuthToken(request, row.email, row.password ?? ENV.demoPassword);
      const res = await request.get(`${ENV.apiBaseUrl}${row.endpoint}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      expect(res.status()).toBe(403);
    });
  }
});
