import { APIRequestContext, expect, Page } from '@playwright/test';

export const ENV = {
  baseUrl: process.env.BASE_URL || 'http://localhost:5173',
  apiBaseUrl: process.env.API_BASE_URL || `${process.env.BASE_URL || 'http://localhost:8080'}/api`,
  mailpitUrl: process.env.MAILPIT_URL || 'http://localhost:8025',
  demoPassword: process.env.DEMO_PASSWORD || 'LeadFlow@123',
};

export const USERS = {
  admin: process.env.ADMIN_EMAIL || 'admin@leadflow.local',
  adminPassword: process.env.ADMIN_PASSWORD || ENV.demoPassword,
  marketingManager: 'marketing.manager@leadflow.local',
  campaignManager1: 'campaign.manager1@leadflow.local',
  agent1: 'agent1@leadflow.local',
  agent2: 'agent2@leadflow.local',
  agent3: 'agent3@leadflow.local',
  underwriter: 'underwriter@leadflow.local',
};

export async function loginAs(
  page: Page,
  email: string,
  password = ENV.demoPassword,
): Promise<void> {
  await page.goto('/login');
  await page.locator('#email').fill(email);
  await page.locator('#password').fill(password);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).not.toHaveURL(/\/login$/);
  await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
}

export async function logout(page: Page): Promise<void> {
  const signOutBtn = page.getByRole('button', { name: 'Sign out' });
  if (await signOutBtn.isVisible()) {
    await signOutBtn.click();
  }
  await expect(page).toHaveURL(/\/login/);
}

export async function getAuthToken(
  request: APIRequestContext,
  email: string,
  password = ENV.demoPassword,
): Promise<string> {
  const response = await request.post(`${ENV.apiBaseUrl}/auth/login`, {
    data: { email, password },
  });
  expect(response.ok()).toBeTruthy();
  const body = await response.json();
  return body.token;
}

export function resolveSalesAgentEmail(agentNameOrEmail: string): string {
  const normalized = agentNameOrEmail.toLowerCase();
  if (normalized.includes('sneha') || normalized.includes('agent2')) {
    return USERS.agent2;
  }
  if (normalized.includes('vikram') || normalized.includes('agent3')) {
    return USERS.agent3;
  }
  return USERS.agent1;
}

export async function waitForEmailByRecipient(
  request: APIRequestContext,
  recipientEmail: string,
  timeoutMs = 20_000,
): Promise<{ ID: string; Subject: string; Text: string; HTML: string }> {
  const deadline = Date.now() + timeoutMs;
  const target = recipientEmail.toLowerCase();

  while (Date.now() < deadline) {
    const listRes = await request.get(`${ENV.mailpitUrl}/api/v1/messages?limit=50`);
    if (listRes.ok()) {
      const payload = (await listRes.json()) as {
        messages?: Array<{ ID: string; To: Array<{ Address: string }> }>;
      };
      const match = (payload.messages || []).find((msg) =>
        (msg.To || []).some((to) => to.Address.toLowerCase() === target),
      );
      if (match) {
        const detailRes = await request.get(`${ENV.mailpitUrl}/api/v1/message/${match.ID}`);
        expect(detailRes.ok()).toBeTruthy();
        return await detailRes.json();
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  throw new Error(`Timed out waiting for Mailpit email to ${recipientEmail}`);
}

export async function createDraftCampaign(
  page: Page,
  opts: {
    name: string;
    product: 'HEALTH' | 'MOTOR' | 'LIFE';
    budget: string;
    description: string;
    startDate?: string;
    endDate?: string;
  },
): Promise<void> {
  const startDate = opts.startDate ?? '2026-01-01';
  const endDate = opts.endDate ?? '2026-12-31';

  await page.waitForLoadState('networkidle');
  await expect(page.getByRole('button', { name: 'New Campaign' })).toBeVisible();
  await page.getByRole('button', { name: 'New Campaign' }).click();

  const nameInput = page.locator('#campaign-name');
  const budgetInput = page.locator('#campaign-budget');
  const startInput = page.locator('#campaign-start-date');
  const endInput = page.locator('#campaign-end-date');
  const descInput = page.locator('#campaign-description');

  await expect(nameInput).toBeVisible();
  await nameInput.click();
  await nameInput.fill(opts.name);
  if ((await nameInput.inputValue()) !== opts.name) {
    await nameInput.fill(opts.name);
  }
  await page.locator('#campaign-product').selectOption(opts.product);
  await budgetInput.fill(opts.budget);
  await startInput.fill(startDate);
  await endInput.fill(endDate);
  await descInput.fill(opts.description);

  await expect(nameInput).toHaveValue(opts.name);
  await expect(budgetInput).toHaveValue(opts.budget);
  await expect(startInput).toHaveValue(startDate);

  await page.getByRole('button', { name: 'Create Campaign' }).click();
  await expect(page.locator('tr', { hasText: opts.name })).toBeVisible();
}

export async function approveAndActivateCampaign(page: Page, campaignName: string): Promise<void> {
  const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
  await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
  await detailPanel.getByRole('button', { name: 'Submit for Approval' }).click();
  await expect(detailPanel).toContainText('PENDING_APPROVAL');

  await logout(page);
  await loginAs(page, USERS.marketingManager);
  await page.goto('/marketing/campaigns');
  await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
  await detailPanel.getByRole('button', { name: 'Approve' }).click();
  await expect(detailPanel).toContainText('APPROVED');
  await detailPanel.getByRole('button', { name: 'Activate' }).click();
  await expect(detailPanel).toContainText('ACTIVE');
}

export function extractCampaignResponsePath(detail: {
  ID: string;
  Text: string;
  HTML: string;
}): string {
  const body = `${detail.Text || ''}\n${detail.HTML || ''}`;
  const match = body.match(/(\/c\/[A-Za-z0-9_-]+\?key=[A-Za-z0-9._~-]+)/);
  if (!match) {
    throw new Error(`Could not find campaign response link in email ${detail.ID}`);
  }
  return match[1];
}
