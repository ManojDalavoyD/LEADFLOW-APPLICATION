import { expect, test } from '@playwright/test';
import {
  ENV,
  USERS,
  approveAndActivateCampaign,
  createDraftCampaign,
  getAuthToken,
  loginAs,
  logout,
} from '../src/helpers';

test.describe('Campaign Lifecycle & CSV Validation (UI + API)', () => {
  let cmToken = '';
  let mmToken = '';

  test.beforeAll(async ({ request }) => {
    cmToken = await getAuthToken(request, USERS.campaignManager1);
    mmToken = await getAuthToken(request, USERS.marketingManager);
  });

  test('UI: Campaign Manager creates DRAFT campaign and edits details before submission', async ({
    page,
  }) => {
    const runId = Date.now();
    const campaignName = `E2E Draft Edit ${runId}`;

    await loginAs(page, USERS.campaignManager1);
    await expect(page).toHaveURL(/\/campaigns/);

    await createDraftCampaign(page, {
      name: campaignName,
      product: 'MOTOR',
      budget: '120000',
      description: 'Initial draft description.',
    });

    const row = page.locator('tr', { hasText: campaignName });
    await expect(row).toContainText('DRAFT');

    await row.getByRole('button', { name: 'View' }).click();
    const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
    await detailPanel.getByRole('button', { name: 'Edit' }).click();
    await page.locator('#campaign-budget').fill('185000');
    await page.locator('#campaign-description').fill('Updated draft description via E2E.');
    await page.getByRole('button', { name: 'Save Changes' }).click();

    await expect(detailPanel).toContainText('Updated draft description via E2E.');
  });

  test('UI: Campaign approval workflow: Submit -> Marketing Manager Approve -> Activate', async ({
    page,
  }) => {
    const runId = Date.now();
    const campaignName = `E2E Approval Flow ${runId}`;

    await loginAs(page, USERS.campaignManager1);
    await createDraftCampaign(page, {
      name: campaignName,
      product: 'HEALTH',
      budget: '250000',
      description: 'Approval workflow test.',
    });
    await approveAndActivateCampaign(page, campaignName);
  });

  test('UI: CSV upload filters ACCEPTED, REJECTED, and DUPLICATE rows accurately', async ({ page }) => {
    const runId = Date.now();
    const campaignName = `E2E CSV Filter ${runId}`;
    const validEmail = `csv.valid.${runId}@example.com`;
    const validPhone = `+919${String(runId).slice(-9)}`;

    await loginAs(page, USERS.campaignManager1);
    await createDraftCampaign(page, {
      name: campaignName,
      product: 'LIFE',
      budget: '200000',
      description: 'CSV filtering E2E campaign.',
    });
    await approveAndActivateCampaign(page, campaignName);

    await logout(page);
    await loginAs(page, USERS.campaignManager1);
    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();

    const csvContent = [
      'full_name,email,phone,age,state,postal_code',
      `Valid Contact ${runId},${validEmail},${validPhone},35,MH,400001`,
      `Duplicate Contact ${runId},${validEmail},${validPhone},35,MH,400001`,
      'Bad Email Row,not-an-email,12345,35,MH,400001',
      'Missing Name Row,,+919999999999,35,MH,400001',
    ].join('\n');

    await page.locator('#csv-upload-input').setInputFiles({
      name: `csv-filter-${runId}.csv`,
      mimeType: 'text/csv',
      buffer: Buffer.from(csvContent, 'utf-8'),
    });
    await page.getByRole('button', { name: 'Upload & Validate CSV' }).click();

    const importPanel = page.getByRole('region', { name: 'Contact CSV Import & Validation' });
    await expect(importPanel).toContainText('1 accepted, 2 rejected, 1 duplicate');
    await expect(importPanel).toContainText('ACCEPTED');
    await expect(importPanel).toContainText('REJECTED');
    await expect(importPanel).toContainText('DUPLICATE');
  });

  test('UI: CSV upload handles all-invalid rows gracefully without crashing', async ({ page }) => {
    const runId = Date.now();
    const campaignName = `E2E CSV AllInvalid ${runId}`;

    await loginAs(page, USERS.campaignManager1);
    await createDraftCampaign(page, {
      name: campaignName,
      product: 'MOTOR',
      budget: '150000',
      description: 'All-invalid CSV test.',
    });

    await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();
    const csvContent = [
      'full_name,email,phone,age,state,postal_code',
      'Invalid One,bad-email,111,10,MH,400001',
      'Invalid Two,also-bad,222,120,MH,400001',
    ].join('\n');

    await page.locator('#csv-upload-input').setInputFiles({
      name: `csv-invalid-${runId}.csv`,
      mimeType: 'text/csv',
      buffer: Buffer.from(csvContent, 'utf-8'),
    });
    await page.getByRole('button', { name: 'Upload & Validate CSV' }).click();

    const importPanel = page.getByRole('region', { name: 'Contact CSV Import & Validation' });
    await expect(importPanel).toContainText('0 accepted, 2 rejected, 0 duplicate');
  });

  for (const productCode of ['HEALTH', 'MOTOR', 'LIFE'] as const) {
    test(`API: Create, Submit, Approve & Activate ${productCode} campaign`, async ({ request }) => {
      const uid = `${Date.now()}-${productCode}`;
      const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
        headers: { Authorization: `Bearer ${cmToken}` },
        data: {
          name: `API Campaign ${uid}`,
          productCode,
          budget: 150000,
          startDate: '2026-01-01',
          endDate: '2026-12-31',
          description: `API lifecycle test for ${productCode}`,
        },
      });
      expect(createRes.status()).toBe(201);
      const created = await createRes.json();
      expect(created.status).toBe('DRAFT');

      const submitRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
        headers: { Authorization: `Bearer ${cmToken}` },
      });
      expect(submitRes.status()).toBe(200);
      expect((await submitRes.json()).status).toBe('PENDING_APPROVAL');

      const approveRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/approve`, {
        headers: { Authorization: `Bearer ${mmToken}` },
      });
      expect(approveRes.status()).toBe(200);
      expect((await approveRes.json()).status).toBe('APPROVED');

      const activateRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/activate`, {
        headers: { Authorization: `Bearer ${mmToken}` },
      });
      expect(activateRes.status()).toBe(200);
      expect((await activateRes.json()).status).toBe('ACTIVE');
    });
  }

  test('API: Marketing Manager can reject a submitted campaign with reason', async ({ request }) => {
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `API Reject ${Date.now()}`,
        productCode: 'MOTOR',
        budget: 100000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Reject test',
      },
    });
    const created = await createRes.json();
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });

    const rejectRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/reject`, {
      headers: { Authorization: `Bearer ${mmToken}` },
      data: { reason: 'Budget documentation incomplete.' },
    });
    expect(rejectRes.status()).toBe(200);
    expect((await rejectRes.json()).status).toBe('REJECTED');
  });

  test('API: Marketing Manager can request changes and Campaign Manager can resubmit', async ({
    request,
  }) => {
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `API ReqChanges ${Date.now()}`,
        productCode: 'HEALTH',
        budget: 100000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Request changes test',
      },
    });
    const created = await createRes.json();
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });

    const reqRes = await request.post(
      `${ENV.apiBaseUrl}/campaigns/${created.id}/request-changes`,
      {
        headers: { Authorization: `Bearer ${mmToken}` },
        data: { reason: 'Clarify target segment.' },
      },
    );
    expect(reqRes.status()).toBe(200);
    expect((await reqRes.json()).status).toBe('REQUESTED_CHANGES');

    const resubmitRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    expect(resubmitRes.status()).toBe(200);
    expect((await resubmitRes.json()).status).toBe('PENDING_APPROVAL');
  });

  test('API: Campaign Manager cannot approve their own campaign (403)', async ({ request }) => {
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `API SelfApprove ${Date.now()}`,
        productCode: 'LIFE',
        budget: 100000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Self approve guard test',
      },
    });
    const created = await createRes.json();
    await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/submit`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });

    const selfApproveRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/approve`, {
      headers: { Authorization: `Bearer ${cmToken}` },
    });
    expect(selfApproveRes.status()).toBe(403);
  });

  test('API: Campaign creation rejects negative budget with 400', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: 'Bad Budget',
        productCode: 'HEALTH',
        budget: -100,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'Negative budget',
      },
    });
    expect(res.status()).toBe(400);
  });

  test('API: Campaign creation rejects endDate before startDate with 400', async ({ request }) => {
    const res = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: 'Bad Dates',
        productCode: 'HEALTH',
        budget: 50000,
        startDate: '2026-12-31',
        endDate: '2026-01-01',
        description: 'Inverted dates',
      },
    });
    expect(res.status()).toBe(400);
  });

  for (const status of ['DRAFT', 'ACTIVE', 'PENDING_APPROVAL'] as const) {
    test(`API: GET /api/campaigns?status=${status} filters correctly`, async ({ request }) => {
      const res = await request.get(`${ENV.apiBaseUrl}/campaigns?status=${status}&size=10`, {
        headers: { Authorization: `Bearer ${mmToken}` },
      });
      expect(res.status()).toBe(200);
      const body = await res.json();
      for (const item of body.items || []) {
        expect(item.status).toBe(status);
      }
    });
  }

  test('API: CSV import stores batch in S3 and generates downloadable reports', async ({
    request,
  }) => {
    const runId = Date.now();
    const createRes = await request.post(`${ENV.apiBaseUrl}/campaigns`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      data: {
        name: `API S3 CSV ${runId}`,
        productCode: 'HEALTH',
        budget: 100000,
        startDate: '2026-01-01',
        endDate: '2026-12-31',
        description: 'S3 CSV import test',
      },
    });
    const created = await createRes.json();

    const csv = [
      'full_name,email,phone,age,state,postal_code',
      `S3 Contact ${runId},s3.csv.${runId}@example.com,+9196${String(runId).slice(-8)},33,MH,400001`,
      'Bad Contact,invalid-email,123,33,MH,400001',
    ].join('\n');

    const importRes = await request.post(`${ENV.apiBaseUrl}/campaigns/${created.id}/imports`, {
      headers: { Authorization: `Bearer ${cmToken}` },
      multipart: {
        file: {
          name: `s3-test-${runId}.csv`,
          mimeType: 'text/csv',
          buffer: Buffer.from(csv, 'utf-8'),
        },
      },
    });
    expect(importRes.status()).toBe(201);
    const batch = await importRes.json();
    expect(batch.acceptedCount).toBe(1);
    expect(batch.rejectedCount).toBe(1);

    const completeCsvRes = await request.get(
      `${ENV.apiBaseUrl}/imports/${batch.id}/report/download`,
      { headers: { Authorization: `Bearer ${cmToken}` } },
    );
    expect(completeCsvRes.status()).toBe(200);
    expect(await completeCsvRes.text()).toContain(`s3.csv.${runId}@example.com`);

    const rejectedCsvRes = await request.get(
      `${ENV.apiBaseUrl}/imports/${batch.id}/report/rejected/download`,
      { headers: { Authorization: `Bearer ${cmToken}` } },
    );
    expect(rejectedCsvRes.status()).toBe(200);
    expect(await rejectedCsvRes.text()).toContain('invalid-email');
  });
});
