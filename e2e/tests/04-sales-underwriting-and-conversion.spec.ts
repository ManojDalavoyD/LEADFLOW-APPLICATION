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

test.describe('Sales Quote, Underwriting & Lead Conversion Workflows', () => {
  let adminToken = '';
  let originalThresholds: Record<string, number> | null = null;

  test.beforeAll(async ({ request }) => {
    adminToken = await getAuthToken(request, USERS.admin, USERS.adminPassword);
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
  });

  test.afterAll(async ({ request }) => {
    if (adminToken && originalThresholds) {
      await request.put(`${ENV.apiBaseUrl}/pricing/thresholds`, {
        headers: { Authorization: `Bearer ${adminToken}` },
        data: { thresholds: originalThresholds },
      });
    }
  });

  test('Above-threshold quote goes to Underwriter, gets approved, and Sales Agent converts lead', async ({
    page,
    browser,
  }) => {
    const runId = Date.now();
    const campaignName = `E2E UW Approve ${runId}`;
    const leadName = `UW Approve Lead ${runId}`;
    const leadEmail = `uw.approve.${runId}@example.com`;
    const leadPhone = `+918${String(runId).slice(-9)}`;

    // Create & activate HEALTH campaign
    await loginAs(page, USERS.campaignManager1);
    await page.getByRole('button', { name: 'New Campaign' }).click();
    await page.locator('#campaign-name').fill(campaignName);
    await page.locator('#campaign-product').selectOption('HEALTH');
    await page.locator('#campaign-budget').fill('250000');
    await page.locator('#campaign-start-date').fill('2026-01-01');
    await page.locator('#campaign-end-date').fill('2026-12-31');
    await page.locator('#campaign-description').fill('Underwriting approval E2E campaign.');
    await page.getByRole('button', { name: 'Create Campaign' }).click();
    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
    await page.getByRole('region', { name: 'Campaign Details' }).getByRole('button', { name: 'Submit for Approval' }).click();

    await logout(page);
    await loginAs(page, USERS.marketingManager);
    await page.goto('/marketing/campaigns');
    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
    const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
    await detailPanel.getByRole('button', { name: 'Approve' }).click();
    await detailPanel.getByRole('button', { name: 'Activate' }).click();

    // Public inquiry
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

    // Find assigned agent
    await page.goto('/marketing/leads');
    await page.locator('#lead-search').fill(leadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();
    const mmLeadRow = page.locator('tr', { hasText: leadName });
    await expect(mmLeadRow).toBeVisible();
    const assignedAgentEmail = resolveSalesAgentEmail(await mmLeadRow.innerText());

    // Sales Agent generates above-threshold quote (17218.75 > 15000)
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

    // Underwriter approves
    await logout(page);
    await loginAs(page, USERS.underwriter);
    const uwRow = page.locator('tr', { hasText: leadName });
    await expect(uwRow).toBeVisible();
    await expect(uwRow).toContainText('Exceeds Threshold');
    await uwRow.getByRole('button', { name: 'Review' }).click();
    await page.locator('#underwriting-decision-reason').fill('Approved in Playwright UW test.');
    await page.getByRole('button', { name: 'Approve Quote' }).click();
    await expect(page.locator('body')).toContainText('approved');

    // Sales Agent converts lead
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

  test('Underwriter rejects high-risk quote with reason and records rejection', async ({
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
});
