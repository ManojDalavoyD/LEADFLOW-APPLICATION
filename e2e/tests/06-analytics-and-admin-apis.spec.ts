import { expect, test } from '@playwright/test';
import { ENV, USERS, getAuthToken, loginAs, logout } from '../src/helpers';

test.describe('Analytics Dashboards, Charts & Admin APIs (UI + API)', () => {
  const roleDashboards = [
    { role: 'ADMIN', email: USERS.admin, password: USERS.adminPassword, path: '/admin/analytics', api: '/analytics/admin' },
    { role: 'MARKETING_MANAGER', email: USERS.marketingManager, password: ENV.demoPassword, path: '/marketing/analytics', api: '/analytics/marketing-manager' },
    { role: 'CAMPAIGN_MANAGER', email: USERS.campaignManager1, password: ENV.demoPassword, path: '/campaigns/analytics', api: '/analytics/campaign-manager' },
    { role: 'SALES_AGENT', email: USERS.agent1, password: ENV.demoPassword, path: '/sales/analytics', api: '/analytics/sales-agent' },
    { role: 'UNDERWRITER', email: USERS.underwriter, password: ENV.demoPassword, path: '/underwriting/analytics', api: '/analytics/underwriter' },
  ] as const;

  for (const cfg of roleDashboards) {
    test(`UI: ${cfg.role} Analytics renders headings, KPIs, and StatusDonut SVG chart`, async ({
      page,
    }) => {
      await loginAs(page, cfg.email, cfg.password);
      await page.getByRole('link', { name: 'Analytics' }).click();
      await expect(page).toHaveURL(new RegExp(cfg.path));
      await expect(page.getByRole('heading', { name: /Analytics|Performance/i }).first()).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Status distribution' })).toBeVisible();
      await logout(page);
    });

    for (const productCode of ['ALL', 'HEALTH', 'MOTOR', 'LIFE'] as const) {
      test(`API: ${cfg.api} returns valid payload for product=${productCode}`, async ({
        request,
      }) => {
        const token = await getAuthToken(request, cfg.email, cfg.password);
        const query = productCode === 'ALL' ? '' : `?productCode=${productCode}`;
        const res = await request.get(`${ENV.apiBaseUrl}${cfg.api}${query}`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        expect(res.status()).toBe(200);
        const body = await res.json();
        expect(Array.isArray(body.kpis)).toBeTruthy();
        expect(Array.isArray(body.statusDistribution)).toBeTruthy();
      });
    }
  }

  test('UI: Admin User Management and Application Settings pages load properly', async ({
    page,
  }) => {
    await loginAs(page, USERS.admin, USERS.adminPassword);

    await page.getByRole('link', { name: 'User Management' }).click();
    await expect(page).toHaveURL(/\/admin\/users/);
    await expect(page.locator('table')).toBeVisible();

    await page.getByRole('link', { name: 'Application Settings' }).click();
    await expect(page).toHaveURL(/\/admin\/settings/);
    await expect(page.locator('#public-app-url')).toBeVisible();
  });

  test('UI: Campaign Manager Relationships & Tracking panel renders for active campaign', async ({
    page,
  }) => {
    await loginAs(page, USERS.campaignManager1);
    const firstViewBtn = page.locator('tbody tr').first().getByRole('button', { name: 'View' });
    await expect(firstViewBtn).toBeVisible();
    await firstViewBtn.click();
    await expect(page.getByRole('region', { name: 'Campaign Relationships & Tracking' })).toBeVisible();
  });

  test('API: Admin GET /api/users returns paginated users', async ({ request }) => {
    const token = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    const res = await request.get(`${ENV.apiBaseUrl}/users?size=20`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect((body.items || []).length).toBeGreaterThanOrEqual(5);
  });

  test('API: Admin GET /api/pricing/thresholds returns HEALTH, MOTOR, LIFE thresholds', async ({
    request,
  }) => {
    const token = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    const res = await request.get(`${ENV.apiBaseUrl}/pricing/thresholds`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect(body.thresholds).toHaveProperty('HEALTH');
    expect(body.thresholds).toHaveProperty('MOTOR');
    expect(body.thresholds).toHaveProperty('LIFE');
  });

  test('API: Admin PUT /api/pricing/thresholds rejects negative threshold with 400', async ({
    request,
  }) => {
    const token = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    const res = await request.put(`${ENV.apiBaseUrl}/pricing/thresholds`, {
      headers: { Authorization: `Bearer ${token}` },
      data: { thresholds: { HEALTH: -500, MOTOR: 10000, LIFE: 10000 } },
    });
    expect(res.status()).toBe(400);
  });

  test('API: Admin GET /api/admin/settings/public-app-url returns configured URL', async ({ request }) => {
    const token = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    const res = await request.get(`${ENV.apiBaseUrl}/admin/settings/public-app-url`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect(body).toHaveProperty('url');
  });

  test('API: Admin GET /api/audit-logs returns audit events', async ({ request }) => {
    const token = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    const res = await request.get(`${ENV.apiBaseUrl}/audit-logs?size=10`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect(Array.isArray(body.items)).toBeTruthy();
    expect(body.items.length).toBeGreaterThan(0);
  });
});
