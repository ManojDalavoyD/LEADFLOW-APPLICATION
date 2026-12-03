import { expect, test } from '@playwright/test';
import {
  ENV,
  USERS,
  extractCampaignResponsePath,
  getAuthToken,
  loginAs,
  logout,
  resolveSalesAgentEmail,
  waitForEmailByRecipient,
} from '../src/helpers';

test.describe('LeadFlow Full End-to-End User Flows & Analytics', () => {
  const runId = Date.now();
  const campaignName = `E2E Full Flow ${runId}`;
  const emailLeadName = `E2E Email Lead ${runId}`;
  const emailLeadEmail = `e2e.email.${runId}@example.com`;
  const emailLeadPhone = `+919${String(runId).slice(-9)}`;

  const homeLeadName = `E2E Home Lead ${runId}`;
  const homeLeadEmail = `e2e.home.${runId}@example.com`;
  const homeLeadPhone = `+918${String(runId).slice(-9)}`;

  let adminToken = '';
  let originalThresholds: Record<string, number> | null = null;
  let mailpitAvailable = false;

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

    try {
      const mp = await request.get(`${ENV.mailpitUrl}/api/v1/info`);
      mailpitAvailable = mp.ok();
    } catch {
      mailpitAvailable = false;
    }
  });

  test.afterAll(async ({ request }) => {
    if (adminToken && originalThresholds) {
      await request.put(`${ENV.apiBaseUrl}/pricing/thresholds`, {
        headers: { Authorization: `Bearer ${adminToken}` },
        data: { thresholds: originalThresholds },
      });
    }
  });

  test('All 5 roles, CSV filtering/validation, email/public response, floating modal, underwriting, conversion, and analytics', async ({
    page,
    browser,
    request,
  }) => {
    // 1. Admin: Settings URL validation & Admin Analytics
    await loginAs(page, USERS.admin, USERS.adminPassword);
    await expect(page).toHaveURL(/\/admin/);

    await page.getByRole('link', { name: 'Application Settings' }).click();
    await expect(page).toHaveURL(/\/admin\/settings/);
    await expect(page.locator('#public-app-url')).toBeVisible();

    await page.getByRole('link', { name: 'Analytics' }).click();
    await expect(page).toHaveURL(/\/admin\/analytics/);
    await expect(page.getByRole('heading', { name: /Analytics/i })).toBeVisible();

    // 2. Campaign Manager: Create Campaign & Submit for Approval
    await logout(page);
    await loginAs(page, USERS.campaignManager1);
    await expect(page).toHaveURL(/\/campaigns/);

    await page.getByRole('button', { name: 'New Campaign' }).click();
    await page.locator('#campaign-name').fill(campaignName);
    await page.locator('#campaign-product').selectOption('HEALTH');
    await page.locator('#campaign-budget').fill('250000');
    await page.locator('#campaign-start-date').fill('2026-01-01');
    await page.locator('#campaign-end-date').fill('2026-12-31');
    await page.locator('#campaign-description').fill('Full E2E Health Shield offer.');
    await page.getByRole('button', { name: 'Create Campaign' }).click();

    const cmRow = page.locator('tr', { hasText: campaignName });
    await expect(cmRow).toBeVisible();
    await cmRow.getByRole('button', { name: 'View' }).click();

    const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
    await detailPanel.getByRole('button', { name: 'Submit for Approval' }).click();
    await expect(detailPanel).toContainText('PENDING_APPROVAL');

    // 3. Marketing Manager: Approve, Activate & Marketing Analytics
    await logout(page);
    await loginAs(page, USERS.marketingManager);
    await page.goto('/marketing/campaigns');

    const mmRow = page.locator('tr', { hasText: campaignName });
    await expect(mmRow).toBeVisible();
    await mmRow.getByRole('button', { name: 'View' }).click();
    await detailPanel.getByRole('button', { name: 'Approve' }).click();
    await expect(detailPanel).toContainText('APPROVED');
    await detailPanel.getByRole('button', { name: 'Activate' }).click();
    await expect(detailPanel).toContainText('ACTIVE');

    await page.getByRole('link', { name: 'Analytics' }).click();
    await expect(page).toHaveURL(/\/marketing\/analytics/);
    await expect(page.getByRole('heading', { name: /Analytics/i })).toBeVisible();

    // 4. Campaign Manager: CSV Upload & Validation Filtering (ACCEPTED, REJECTED, DUPLICATE)
    await logout(page);
    await loginAs(page, USERS.campaignManager1);
    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();

    const csvContent = [
      'full_name,email,phone,age,state,postal_code',
      `${emailLeadName},${emailLeadEmail},${emailLeadPhone},45,MH,400001`,
      `Duplicate Row,${emailLeadEmail},${emailLeadPhone},45,MH,400001`,
      'Invalid Row,not-an-email,12345,45,MH,400001',
    ].join('\n');

    await page.locator('#csv-upload-input').setInputFiles({
      name: `e2e-contacts-${runId}.csv`,
      mimeType: 'text/csv',
      buffer: Buffer.from(csvContent, 'utf-8'),
    });
    await page.getByRole('button', { name: 'Upload & Validate CSV' }).click();

    const importPanel = page.getByRole('region', { name: 'Contact CSV Import & Validation' });
    await expect(importPanel).toContainText('1 accepted, 1 rejected, 1 duplicate');
    await expect(importPanel).toContainText('ACCEPTED');
    await expect(importPanel).toContainText('REJECTED');
    await expect(importPanel).toContainText('DUPLICATE');

    // 5. Email Distribution & Customer Response (or Home Page Inquiry when Mailpit isn't used)
    if (mailpitAvailable) {
      await detailPanel.getByRole('button', { name: 'Send Campaign' }).click();
      const confirmDialog = page.getByRole('dialog', {
        name: 'Confirm Campaign Email Distribution',
      });
      await confirmDialog.getByRole('button', { name: 'Confirm Send' }).click();
      await expect(confirmDialog).toBeHidden();

      const emailDetail = await waitForEmailByRecipient(request, emailLeadEmail);
      const responsePath = extractCampaignResponsePath(emailDetail);

      const publicCtx = await browser.newContext({ baseURL: ENV.baseUrl });
      const publicPage = await publicCtx.newPage();
      try {
        await publicPage.goto(responsePath);
        await publicPage.locator('#resp-phone').fill(emailLeadPhone);
        await publicPage.locator('#resp-age').fill('45');
        await publicPage.locator('#resp-coverage').fill('500000');
        await publicPage.getByRole('checkbox').check();
        await publicPage.getByRole('button', { name: 'Submit Response' }).click();
        await expect(publicPage.getByRole('region', { name: 'Response Confirmation' })).toContainText(
          'Thank You!',
        );
      } finally {
        await publicCtx.close();
      }
    }

    // 5b. Public Home Page Running Campaign Card Inquiry
    const homeCtx = await browser.newContext({ baseURL: ENV.baseUrl });
    const homePage = await homeCtx.newPage();
    try {
      await homePage.goto('/');
      const card = homePage.locator('article', { hasText: campaignName });
      await expect(card).toBeVisible();
      await card.getByRole('button', { name: 'Request Quote' }).click();

      const inquiryDialog = homePage.getByRole('dialog');
      await expect(inquiryDialog).toBeVisible();
      await inquiryDialog.locator('#home-fullName').fill(homeLeadName);
      await inquiryDialog.locator('#home-email').fill(homeLeadEmail);
      await inquiryDialog.locator('#home-phone').fill(homeLeadPhone);
      await inquiryDialog.locator('#home-age').fill('45');
      await inquiryDialog.locator('#home-coverage').fill('500000');
      await inquiryDialog.getByRole('checkbox').check();
      await inquiryDialog.getByRole('button', { name: 'Submit Inquiry' }).click();
      await expect(inquiryDialog).toContainText('Thank you!');
    } finally {
      await homeCtx.close();
    }

    // 6. Verify Assigned Sales Agent via Marketing Manager Leads View
    await logout(page);
    await loginAs(page, USERS.marketingManager);
    await page.goto('/marketing/leads');
    await page.locator('#lead-search').fill(homeLeadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();

    const mmLeadRow = page.locator('tr', { hasText: homeLeadName });
    await expect(mmLeadRow).toBeVisible();
    const assignedAgentEmail = resolveSalesAgentEmail(await mmLeadRow.innerText());

    // 7. Sales Agent: Floating Modal, Quote Generation & Sales Analytics
    await logout(page);
    await loginAs(page, assignedAgentEmail);
    await expect(page).toHaveURL(/\/sales/);

    await page.locator('#lead-search').fill(homeLeadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();

    const agentLeadRow = page
      .locator('tr', { hasText: homeLeadEmail })
      .filter({ has: page.getByRole('button', { name: 'View Details' }) })
      .last();
    await expect(agentLeadRow).toBeVisible();
    await agentLeadRow.getByRole('button', { name: 'View Details' }).click();

    const leadDialog = page.getByRole('dialog', { name: 'Lead and Customer Details' });
    await expect(leadDialog).toBeVisible();
    await leadDialog.locator('#quote-customer-age').fill('45');
    await leadDialog.locator('#quote-coverage-amount').fill('500000');
    await leadDialog.getByRole('button', { name: 'Generate Quote' }).click();
    await expect(leadDialog.locator('tr', { hasText: 'LFQ-' })).toContainText('17218.75');
    await leadDialog.getByRole('button', { name: 'Close' }).click();

    await page.getByRole('link', { name: 'Analytics' }).click();
    await expect(page).toHaveURL(/\/sales\/analytics/);
    await expect(page.getByRole('heading', { name: /Analytics/i })).toBeVisible();

    // 8. Underwriter: Queue, Campaign Manager & Threshold Badge, Approval, Underwriting Analytics
    await logout(page);
    await loginAs(page, USERS.underwriter);
    await expect(page).toHaveURL(/\/underwriting/);

    const uwRow = page.locator('tr', { hasText: homeLeadName });
    await expect(uwRow).toBeVisible();
    await expect(uwRow).toContainText('Rohan CampaignLead');
    await expect(uwRow).toContainText('Exceeds Threshold');
    await uwRow.getByRole('button', { name: 'Review' }).click();

    await page
      .locator('#underwriting-decision-reason')
      .fill('Approved in Playwright full E2E suite.');
    await page.getByRole('button', { name: 'Approve Quote' }).click();
    await expect(page.locator('body')).toContainText('approved');

    await page.getByRole('link', { name: 'Analytics' }).click();
    await expect(page).toHaveURL(/\/underwriting\/analytics/);
    await expect(page.getByRole('heading', { name: /Analytics/i })).toBeVisible();

    // 9. Sales Agent: Convert Lead & RBAC Negative Check
    await logout(page);
    await loginAs(page, assignedAgentEmail);
    await page.locator('#lead-search').fill(homeLeadEmail);
    await page.getByRole('button', { name: 'Apply' }).click();

    const agentLeadRow2 = page
      .locator('tr', { hasText: homeLeadEmail })
      .filter({ has: page.getByRole('button', { name: 'View Details' }) })
      .last();
    await agentLeadRow2.getByRole('button', { name: 'View Details' }).click();
    await leadDialog.getByRole('button', { name: 'Convert Lead' }).click();
    await expect(agentLeadRow2).toContainText('CONVERTED');
    await leadDialog.getByRole('button', { name: 'Close' }).click();

    // RBAC check: Sales Agent cannot open Admin Analytics API
    const agentToken = await getAuthToken(request, assignedAgentEmail);
    const forbiddenRes = await request.get(`${ENV.apiBaseUrl}/analytics/admin`, {
      headers: { Authorization: `Bearer ${agentToken}` },
    });
    expect(forbiddenRes.status()).toBe(403);

    // 10. Campaign Manager: Relationships Panel & Campaign Analytics
    await logout(page);
    await loginAs(page, USERS.campaignManager1);
    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
    const relPanel = page.getByRole('region', { name: 'Campaign Relationships & Tracking' });
    await expect(relPanel).toContainText(homeLeadName);
    await expect(relPanel).toContainText('CONVERTED');

    await page.getByRole('link', { name: 'Analytics' }).click();
    await expect(page).toHaveURL(/\/campaigns\/analytics/);
    await expect(page.getByRole('heading', { name: /Analytics/i })).toBeVisible();
  });
});
