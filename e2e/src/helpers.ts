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
