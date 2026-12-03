import { expect, test } from '@playwright/test';

test.describe('Public Smoke & Connectivity', () => {
  test('Home page loads, shows Backend UP, Running Campaigns section, and Login route works', async ({
    page,
  }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'LeadFlow Insurance Platform' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Running Insurance Campaigns' })).toBeVisible();
    await expect(page.getByText('Backend status: UP')).toBeVisible();

    await page.getByRole('link', { name: 'Staff Login' }).click();
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByRole('heading', { name: 'Employee Sign In' })).toBeVisible();
  });

  test('Unauthenticated access to protected routes redirects to /login', async ({ page }) => {
    for (const route of ['/admin', '/marketing', '/campaigns', '/sales', '/underwriting']) {
      await page.goto(route);
      await expect(page).toHaveURL(/\/login/);
    }
  });
});
