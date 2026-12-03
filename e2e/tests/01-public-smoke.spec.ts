import { expect, test } from '@playwright/test';
import { ENV } from '../src/helpers';

test.describe('Public Smoke, Catalog & Inquiry Workflows (UI + API)', () => {
  test('Home page loads, Backend health is UP, Campaigns heading, and Login route works', async ({
    page,
    request,
  }) => {
    const healthRes = await request.get(`${ENV.baseUrl}/actuator/health`);
    expect(healthRes.ok()).toBeTruthy();

    await page.goto('/');
    await expect(
      page.getByRole('heading', { name: /Find cover that fits the life/i }),
    ).toBeVisible();
    await expect(
      page.getByRole('heading', { name: 'Campaigns tailored for what matters' }),
    ).toBeVisible();

    await page.getByRole('link', { name: 'Staff Login' }).click();
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByRole('heading', { name: 'Employee Sign In' })).toBeVisible();
  });

  test('Home page displays seeded HEALTH, MOTOR, and LIFE campaign cards', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('article').first()).toBeVisible();
    await expect(page.locator('body')).toContainText(/HEALTH/i);
    await expect(page.locator('body')).toContainText(/MOTOR/i);
    await expect(page.locator('body')).toContainText(/LIFE/i);
  });

  test('Public inquiry form validates consent before submitting and succeeds with valid data', async ({
    page,
  }) => {
    const runId = Date.now();
    await page.goto('/');

    const firstCard = page.locator('article').first();
    await expect(firstCard).toBeVisible();
    await firstCard.getByRole('button', { name: 'Request Quote' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();

    await dialog.locator('#home-fullName').fill(`Public Inquiry ${runId}`);
    await dialog.locator('#home-email').fill(`public.inquiry.${runId}@example.com`);
    await dialog.locator('#home-phone').fill(`+919${String(runId).slice(-9)}`);
    await dialog.locator('#home-age').fill('34');
    await dialog.locator('#home-coverage').fill('300000');

    await dialog.getByRole('button', { name: 'Submit Inquiry' }).click();
    await expect(dialog).not.toContainText('Thank you!');

    await dialog.getByRole('checkbox').check();
    await dialog.getByRole('button', { name: 'Submit Inquiry' }).click();
    await expect(dialog).toContainText('Thank you!');
  });

  for (const route of ['/admin', '/marketing', '/campaigns', '/sales', '/underwriting', '/profile']) {
    test(`Unauthenticated access to ${route} redirects to /login`, async ({ page }) => {
      await page.goto(route);
      await expect(page).toHaveURL(/\/login/);
    });
  }

  test('API: GET /actuator/health returns UP', async ({ request }) => {
    const res = await request.get(`${ENV.baseUrl}/actuator/health`);
    expect(res.status()).toBe(200);
    const json = await res.json();
    expect(json.status).toBe('UP');
  });

  test('API: GET /api/public/campaigns returns active campaigns list', async ({ request }) => {
    const res = await request.get(`${ENV.apiBaseUrl}/public/campaigns`);
    expect(res.status()).toBe(200);
    const items = await res.json();
    expect(Array.isArray(items)).toBeTruthy();
    expect(items.length).toBeGreaterThan(0);
  });

  test('API: POST /api/public/campaigns/INVALID-CODE/inquire returns 404', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/public/campaigns/INVALID-CODE-999/inquire`, {
      data: {
        fullName: 'Test User',
        email: 'invalid.code@example.com',
        phone: '+919876543210',
        age: 30,
        coverageAmount: 250000,
        consentGiven: true,
      },
    });
    expect(res.status()).toBe(404);
  });

  test('API: POST /api/public/campaigns/{code}/inquire rejects missing consent with 400', async ({
    request,
  }) => {
    const camps = await (await request.get(`${ENV.apiBaseUrl}/public/campaigns`)).json();
    const code = camps[0].campaignCode;
    const res = await request.post(`${ENV.apiBaseUrl}/public/campaigns/${code}/inquire`, {
      data: {
        fullName: 'No Consent User',
        email: 'noconsent@example.com',
        phone: '+919876543211',
        age: 30,
        coverageAmount: 250000,
        consentGiven: false,
      },
    });
    expect(res.status()).toBe(400);
  });

  test('API: POST /api/public/campaigns/{code}/inquire rejects invalid phone with 400', async ({
    request,
  }) => {
    const camps = await (await request.get(`${ENV.apiBaseUrl}/public/campaigns`)).json();
    const code = camps[0].campaignCode;
    const res = await request.post(`${ENV.apiBaseUrl}/public/campaigns/${code}/inquire`, {
      data: {
        fullName: 'Bad Phone User',
        email: 'badphone@example.com',
        phone: '12345',
        age: 30,
        coverageAmount: 250000,
        consentGiven: true,
      },
    });
    expect(res.status()).toBe(400);
  });

  test('API: GET /api/public/campaigns/resolve rejects invalid token', async ({ request }) => {
    const res = await request.get(`${ENV.apiBaseUrl}/public/campaigns/resolve?token=bad-token-123`);
    expect([400, 404, 410]).toContain(res.status());
  });
});
