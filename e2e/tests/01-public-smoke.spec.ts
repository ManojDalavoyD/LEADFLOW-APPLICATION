import { expect, test } from '@playwright/test';

test.describe('Public Smoke & Inquiry Workflows', () => {
  test('Home page loads, Backend health is UP, Running Campaigns section, and Login route works', async ({
    page,
    request,
  }) => {
    const healthRes = await request.get('/actuator/health');
    expect(healthRes.ok()).toBeTruthy();

    await page.goto('/');
    await expect(
      page.getByRole('heading', { name: /Find cover that fits the life/i }),
    ).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Running Insurance Campaigns' })).toBeVisible();

    await page.getByRole('link', { name: 'Staff Login' }).click();
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByRole('heading', { name: 'Employee Sign In' })).toBeVisible();
  });

  test('Running Insurance Campaigns displays seeded HEALTH, MOTOR, and LIFE cards', async ({
    page,
  }) => {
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

    // Submit without consent -> dialog remains open (validation blocks submission)
    await dialog.getByRole('button', { name: 'Submit Inquiry' }).click();
    await expect(dialog).not.toContainText('Thank you!');

    // Check consent and submit -> confirmation shown
    await dialog.getByRole('checkbox').check();
    await dialog.getByRole('button', { name: 'Submit Inquiry' }).click();
    await expect(dialog).toContainText('Thank you!');
  });

  test('Unauthenticated access to protected routes redirects to /login', async ({ page }) => {
    for (const route of ['/admin', '/marketing', '/campaigns', '/sales', '/underwriting']) {
      await page.goto(route);
      await expect(page).toHaveURL(/\/login/);
    }
  });
});
