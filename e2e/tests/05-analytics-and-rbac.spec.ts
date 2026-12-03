import { expect, test } from '@playwright/test';
import { ENV, USERS, getAuthToken, loginAs, logout } from '../src/helpers';

test.describe('Analytics Dashboards, Settings & RBAC Security', () => {
  test('All 5 role Analytics pages load and render analytics headings', async ({ page }) => {
    const roleChecks = [
      { email: USERS.admin, password: USERS.adminPassword, path: '/admin/analytics' },
      { email: USERS.marketingManager, password: ENV.demoPassword, path: '/marketing/analytics' },
      { email: USERS.campaignManager1, password: ENV.demoPassword, path: '/campaigns/analytics' },
      { email: USERS.agent1, password: ENV.demoPassword, path: '/sales/analytics' },
      { email: USERS.underwriter, password: ENV.demoPassword, path: '/underwriting/analytics' },
    ];

    for (const check of roleChecks) {
      await loginAs(page, check.email, check.password);
      await page.getByRole('link', { name: 'Analytics' }).click();
      await expect(page).toHaveURL(new RegExp(check.path));
      await expect(page.getByRole('heading', { name: /Analytics|Performance/i }).first()).toBeVisible();
      await logout(page);
    }
  });

  test('Admin Application Settings and Campaign Relationships panel render correctly', async ({
    page,
  }) => {
    await loginAs(page, USERS.admin, USERS.adminPassword);
    await page.getByRole('link', { name: 'Application Settings' }).click();
    await expect(page).toHaveURL(/\/admin\/settings/);
    await expect(page.locator('#public-app-url')).toBeVisible();

    await logout(page);
    await loginAs(page, USERS.campaignManager1);
    const firstViewBtn = page.locator('tbody tr').first().getByRole('button', { name: 'View' });
    await expect(firstViewBtn).toBeVisible();
    await firstViewBtn.click();
    await expect(page.getByRole('region', { name: 'Campaign Relationships & Tracking' })).toBeVisible();
  });

  test('RBAC blocks unauthorized API calls across roles with HTTP 403', async ({ request }) => {
    const agentToken = await getAuthToken(request, USERS.agent1);
    const uwToken = await getAuthToken(request, USERS.underwriter);

    const adminAnalyticsRes = await request.get(`${ENV.apiBaseUrl}/analytics/admin`, {
      headers: { Authorization: `Bearer ${agentToken}` },
    });
    expect(adminAnalyticsRes.status()).toBe(403);

    const usersRes = await request.get(`${ENV.apiBaseUrl}/users`, {
      headers: { Authorization: `Bearer ${agentToken}` },
    });
    expect(usersRes.status()).toBe(403);

    const campaignsRes = await request.get(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${uwToken}` },
    });
    expect(campaignsRes.status()).toBe(403);
  });
});
