import { expect, test } from '@playwright/test';
import { ENV, USERS, getAuthToken, loginAs } from '../src/helpers';

test.describe('Email Distribution, Templates & AWS SES Safeguards (UI + API)', () => {
  let cmToken = '';
  let mmToken = '';
  let adminToken = '';
  let agentToken = '';
  let uwToken = '';
  let activeCampaignId = 0;

  test.beforeAll(async ({ request }) => {
    adminToken = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    mmToken = await getAuthToken(request, USERS.marketingManager);
    cmToken = await getAuthToken(request, USERS.campaignManager1);
    agentToken = await getAuthToken(request, USERS.agent1);
    uwToken = await getAuthToken(request, USERS.underwriter);

    const listRes = await request.get(`${ENV.apiBaseUrl}/campaigns?status=ACTIVE&size=5`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    const listBody = await listRes.json();
    activeCampaignId = listBody.items[0].id;
  });

  test('API: Email statistics endpoint returns valid funnel counts for Campaign Manager', async ({
    request,
  }) => {
    const res = await request.get(
      `${ENV.apiBaseUrl}/campaigns/${activeCampaignId}/email-statistics`,
      { headers: { Authorization: `Bearer ${cmToken}` } },
    );
    expect(res.status()).toBe(200);
    const stats = await res.json();
    expect(stats).toHaveProperty('sentCount');
    expect(stats).toHaveProperty('failedMessagesCount');
  });

  test('API: Email statistics accessible by Admin and Marketing Manager', async ({ request }) => {
    for (const token of [adminToken, mmToken]) {
      const res = await request.get(
        `${ENV.apiBaseUrl}/campaigns/${activeCampaignId}/email-statistics`,
        { headers: { Authorization: `Bearer ${token}` } },
      );
      expect(res.status()).toBe(200);
    }
  });

  test('API: Sales Agent and Underwriter are forbidden (403) from sending or viewing email stats', async ({
    request,
  }) => {
    for (const token of [agentToken, uwToken]) {
      const statsRes = await request.get(
        `${ENV.apiBaseUrl}/campaigns/${activeCampaignId}/email-statistics`,
        { headers: { Authorization: `Bearer ${token}` } },
      );
      expect(statsRes.status()).toBe(403);

      const sendRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${activeCampaignId}/send`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      expect(sendRes.status()).toBe(403);
    }
  });

  test('API: Sending emails on a DRAFT campaign is rejected with 400', async ({ request }) => {
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `Draft Send Guard ${Date.now()}`,
        productCode: 'HEALTH',
        budget: 50000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Draft email send guard test',
      },
    });
    const draft = await createRes.json();

    const sendRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${draft.id}/send`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    expect(sendRes.status()).toBe(400);
  });

  test('API: Re-sending an ACTIVE campaign with no pending contacts is idempotent (0 sent)', async ({
    request,
  }) => {
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `Idempotent Send ${Date.now()}`,
        productCode: 'MOTOR',
        budget: 75000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Idempotent send test',
      },
    });
    const created = await createRes.json();
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/approve`, {
      headers: { Authorization: `Bearer ${mmToken}` },
    });
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/activate`, {
      headers: { Authorization: `Bearer ${mmToken}` },
    });

    const sendRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/send`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    expect(sendRes.status()).toBe(200);
    const result = await sendRes.json();
    expect(result.eligibleCount).toBe(0);
    expect(result.sentCount).toBe(0);
    expect(result.failedCount).toBe(0);
  });

  test('UI: Campaign Manager can trigger Send Campaign confirmation dialog on an ACTIVE campaign', async ({
    page,
  }) => {
    await loginAs(page, USERS.campaignManager1);
    const activeRow = page.locator('tbody tr', { hasText: 'ACTIVE' }).first();
    await expect(activeRow).toBeVisible();
    await activeRow.getByRole('button', { name: 'View' }).click();

    const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
    await detailPanel.getByRole('button', { name: 'Send Campaign' }).click();
    const confirmDialog = page.getByRole('dialog', {
      name: 'Confirm Campaign Email Distribution',
    });
    await expect(confirmDialog).toBeVisible();
    await confirmDialog.getByRole('button', { name: 'Confirm Send' }).click();
    await expect(confirmDialog).toBeHidden();
  });
});
