import { expect, test } from '@playwright/test';
import {
  USERS,
  approveAndActivateCampaign,
  createDraftCampaign,
  loginAs,
  logout,
} from '../src/helpers';

test.describe('Campaign Lifecycle & CSV Validation Workflows', () => {
  test('Campaign Manager creates DRAFT campaign and edits details before submission', async ({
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

  test('Campaign approval workflow: Submit -> Marketing Manager Approve -> Activate', async ({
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

  test('CSV upload filters ACCEPTED, REJECTED, and DUPLICATE rows accurately', async ({ page }) => {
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

  test('CSV upload handles all-invalid rows gracefully without crashing', async ({ page }) => {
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
});
