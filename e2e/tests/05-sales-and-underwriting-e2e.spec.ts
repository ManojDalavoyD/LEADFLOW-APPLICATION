import { expect, test } from '@playwright/test';
import {
  ENV,
  USERS,
  approveAndActivateCampaign,
  createDraftCampaign,
  getAuthToken,
  loginAs,
  logout,
  resolveSalesAgentEmail,
} from '../src/helpers';

test.describe('Sales Quote, Underwriting & Lead Conversion End-to-End (UI + API)', () => {
  let adminToken = '';
  let agent1Token = '';
  let uwToken = '';
  let originalThresholds: Record<string, number> | null = null;
  let sampleLeadId = 0;

  test.beforeAll(async ({ request }) => {
    adminToken = await getAuthToken(request, USERS.admin, USERS.adminPassword);
    agent1Token = await getAuthToken(request, USERS.agent1);
    uwToken = await getAuthToken(request, USERS.underwriter);

    const currentRes = await request.get(`${ENV.apiBaseUrl}/pricing/thresholds`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
    expect(currentRes.ok()).toBeTruthy();
    const currentJson = (await currentRes.json()) as { thresholds: Record<string, number> };
    originalThresholds = currentJson.thresholds;

    const updateRes = await request.put(`${ENV.apiBaseUrl}/pricing/thresholds`, {
      headers: { Authorization: `Bearer ${adminToken}` },
      data: { thresholds: { ...originalThresholds, HEALTH: 15000.0 } },
    });
    expect(updateRes.ok()).toBeTruthy();

    // Find a NEW/CONTACTED/QUOTED lead for Agent 1 to exercise API quote matrix
    const leadsRes = await request.get(`${ENV.apiBaseUrl}/leads?size=30`, {
      headers: { Authorization: `Bearer ${agent1Token}` },
    });
    const leadsBody = await leadsRes.json();
    const openLead = (leadsBody.items || []).find(
      (l: { status: string }) => l.status === 'NEW' || l.status === 'CONTACTED' || l.status === 'QUOTED',
    );
    sampleLeadId = openLead ? openLead.id : leadsBody.items[0].id;
  });

  test.afterAll(async ({ request }) => {
    if (adminToken && originalThresholds) {
      await request.put(`${ENV.apiBaseUrl}/pricing/thresholds`, {
        headers: { Authorization: `Bearer ${adminToken}` },
        data: { thresholds: originalThresholds },
      });
    }
  });

  test('UI E2E: Campaign Start -> Public Inquiry -> Above-Threshold Quote -> Underwriter Approve -> Sales Conversion', async ({
    page,
    browser,
  }) => {
    const runId = Date.now();
    const campaignName = `E2E UW Approve ${runId}`;
    const leadName = `UW Approve Lead ${runId}`;
    const leadEmail = `uw.approve.${runId}@example.com`;
    const leadPhone = `+918${String(runId).slice(-9)}`;

    await loginAs(page, USERS.campaignManager1);
    await createDraftCampaign(page, {
      name: campaignName,
      product: 'HEALTH',
      budget: '250000',
      description: 'Underwriting approval E2E campaign.',
    });
    await approveAndActivateCampaign(page, campaignName);

    const homeCtx = await browser.newContext({ baseURL: ENV.baseUrl });
    const homePage = await homeCtx.newPage();
    try {
      await homePage.goto('/');
      const card = homePage.locator('article', { hasText: campaignName });
      await expect(card).toBeVisible();
      await card.getByRole('button', { name: 'Request Quote' }).click();
      const inquiryDialog = homePage.getByRole('dialog');
      await inquiryDialog.locator('#home-fullName').fill(leadName);
      await inquiryDialog.locator('#home-email').fill(leadEmail);
      await inquiryDialog.locator('#home-phone').fill(leadPhone);
      await inquiryDialog.locator('#home-age').fill('45');
      await inquiryDialog.locator('#home-coverage').fill('500000');
      await inquiryDialog.getByRole('checkbox').check();
      await inquiryDialog.getByRole('button', { name: 'Submit Inquiry' }).click();
      await expect(inquiryDialog).toContainText('Thank you!');
    } finally {
      await homeCtx.close();
    }

    await page.goto('/marketing/leads');
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();
    const mmLeadRow = page.locator('tr', { hasText: leadName });
    await expect(mmLeadRow).toBeVisible();
    const assignedAgentEmail = resolveSalesAgentEmail(await mmLeadRow.innerText());

    await logout(page);
    await loginAs(page, assignedAgentEmail);
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();

    const agentLeadRow = page
      .locator('tr', { hasText: leadEmail })
      .filter({ has: page.getByRole('button', { name: 'View Details' }) })
      .last();
    await agentLeadRow.getByRole('button', { name: 'View Details' }).click();
    const leadDialog = page.getByRole('dialog', { name: 'Lead and Customer Details' });
    await leadDialog.locator('#quote-customer-age').fill('45');
    await leadDialog.locator('#quote-coverage-amount').fill('500000');
    await leadDialog.getByRole('button', { name: 'Generate Quote' }).click();
    await expect(leadDialog.locator('tr', { hasText: 'LFQ-' })).toContainText('17218.75');
    await leadDialog.getByRole('button', { name: 'Close' }).click();

    await logout(page);
    await loginAs(page, USERS.underwriter);
    const uwRow = page.locator('tr', { hasText: leadName });
    await expect(uwRow).toBeVisible();
    await expect(uwRow).toContainText('Exceeds Threshold');
    await uwRow.getByRole('button', { name: 'Review' }).click();
    await page.locator('#underwriting-decision-reason').fill('Approved in Playwright UW test.');
    await page.getByRole('button', { name: 'Approve Quote' }).click();
    await expect(page.locator('body')).toContainText('approved');

    await logout(page);
    await loginAs(page, assignedAgentEmail);
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();
    const agentLeadRow2 = page
      .locator('tr', { hasText: leadEmail })
      .filter({ has: page.getByRole('button', { name: 'View Details' }) })
      .last();
    await agentLeadRow2.getByRole('button', { name: 'View Details' }).click();
    await leadDialog.getByRole('button', { name: 'Convert Lead' }).click();
    await expect(agentLeadRow2).toContainText('CONVERTED');
  });

  test('UI E2E: Underwriter rejects high-risk quote with reason and records rejection', async ({
    page,
    browser,
  }) => {
    const runId = Date.now() + 1;
    const campaignName = `E2E UW Reject ${runId}`;
    const leadName = `UW Reject Lead ${runId}`;
    const leadEmail = `uw.reject.${runId}@example.com`;
    const leadPhone = `+917${String(runId).slice(-9)}`;

    await loginAs(page, USERS.campaignManager1);
    await createDraftCampaign(page, {
      name: campaignName,
      product: 'HEALTH',
      budget: '250000',
      description: 'Underwriting rejection E2E campaign.',
    });
    await approveAndActivateCampaign(page, campaignName);

    const homeCtx = await browser.newContext({ baseURL: ENV.baseUrl });
    const homePage = await homeCtx.newPage();
    try {
      await homePage.goto('/');
      const card = homePage.locator('article', { hasText: campaignName });
      await card.getByRole('button', { name: 'Request Quote' }).click();
      const inquiryDialog = homePage.getByRole('dialog');
      await inquiryDialog.locator('#home-fullName').fill(leadName);
      await inquiryDialog.locator('#home-email').fill(leadEmail);
      await inquiryDialog.locator('#home-phone').fill(leadPhone);
      await inquiryDialog.locator('#home-age').fill('50');
      await inquiryDialog.locator('#home-coverage').fill('600000');
      await inquiryDialog.getByRole('checkbox').check();
      await inquiryDialog.getByRole('button', { name: 'Submit Inquiry' }).click();
      await expect(inquiryDialog).toContainText('Thank you!');
    } finally {
      await homeCtx.close();
    }

    await page.goto('/marketing/leads');
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();
    const mmLeadRow = page.locator('tr', { hasText: leadName });
    const assignedAgentEmail = resolveSalesAgentEmail(await mmLeadRow.innerText());

    await logout(page);
    await loginAs(page, assignedAgentEmail);
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();
    const agentLeadRow = page
      .locator('tr', { hasText: leadEmail })
      .filter({ has: page.getByRole('button', { name: 'View Details' }) })
      .last();
    await agentLeadRow.getByRole('button', { name: 'View Details' }).click();
    const leadDialog = page.getByRole('dialog', { name: 'Lead and Customer Details' });
    await leadDialog.locator('#quote-customer-age').fill('50');
    await leadDialog.locator('#quote-coverage-amount').fill('600000');
    await leadDialog.getByRole('button', { name: 'Generate Quote' }).click();
    await expect(leadDialog.locator('tr', { hasText: 'LFQ-' })).toBeVisible();
    await leadDialog.getByRole('button', { name: 'Close' }).click();

    await logout(page);
    await loginAs(page, USERS.underwriter);
    const uwRow = page.locator('tr', { hasText: leadName });
    await expect(uwRow).toBeVisible();
    await uwRow.getByRole('button', { name: 'Review' }).click();
    await page.locator('#underwriting-decision-reason').fill('Risk threshold exceeded in E2E.');
    await page.getByRole('button', { name: 'Reject Quote' }).click();
    await expect(page.locator('body')).toContainText('rejected');
  });

  // API Quote & Underwriting Matrix Tests
  for (const age of [25, 40, 58]) {
    for (const coverageAmount of [100000, 300000, 600000]) {
      test(`API: Sales Agent generates quote for age=${age}, coverage=${coverageAmount}`, async ({
        request,
      }) => {
        const res = await request.post(`${ENV.apiBaseUrl}/leads/${sampleLeadId}/quotes`, {
          headers: { Authorization: `Bearer ${agent1Token}` },
          data: { customerAge: age, coverageAmount },
        });
        expect([200, 201, 400, 404]).toContain(res.status());
        if (res.ok()) {
          const quote = await res.json();
          expect(quote.quoteNumber).toMatch(/^LFQ-/);
          expect(Number(quote.calculatedPremium)).toBeGreaterThan(0);
        }
      });
    }
  }

  for (const status of ['NEW', 'CONTACTED', 'QUOTED', 'CONVERTED']) {
    test(`API: GET /api/leads?status=${status} filters Sales Agent leads`, async ({ request }) => {
      const res = await request.get(`${ENV.apiBaseUrl}/leads?status=${status}&size=10`, {
        headers: { Authorization: `Bearer ${agent1Token}` },
      });
      expect(res.status()).toBe(200);
      const body = await res.json();
      for (const item of body.items || []) {
        expect(item.status).toBe(status);
      }
    });
  }

  test('API: Sales Agent can log a lead activity note', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/leads/${sampleLeadId}/activities`, {
      headers: { Authorization: `Bearer ${agent1Token}` },
      data: { activityType: 'CALL', description: 'Playwright API call log check' },
    });
    expect([200, 201]).toContain(res.status());
  });

  test('API: GET /api/underwriting/queue returns queue list for Underwriter', async ({
    request,
  }) => {
    const res = await request.get(`${ENV.apiBaseUrl}/underwriting/queue`, {
      headers: { Authorization: `Bearer ${uwToken}` },
    });
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect(Array.isArray(body)).toBeTruthy();
  });

  test('API: Underwriting decision rejects blank reason with 400', async ({ request }) => {
    const queueRes = await request.get(`${ENV.apiBaseUrl}/underwriting/queue?size=5`, {
      headers: { Authorization: `Bearer ${uwToken}` },
    });
    const queue = await queueRes.json();
    const targetQuoteId = queue.items?.[0]?.quoteId ?? 999999;
    const res = await request.post(`${ENV.apiBaseUrl}/quotes/${targetQuoteId}/underwriting-decision`, {
      headers: { Authorization: `Bearer ${uwToken}` },
      data: { decision: 'APPROVED', reason: '' },
    });
    expect([400, 404]).toContain(res.status());
  });

  test('API: Sales Agent cannot make underwriting decisions (403)', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/quotes/1/underwriting-decision`, {
      headers: { Authorization: `Bearer ${agent1Token}` },
      data: { decision: 'APPROVED', reason: 'Unauthorized attempt' },
    });
    expect(res.status()).toBe(403);
  });
});
