import { expect, test } from '@playwright/test';
import {
  USERS,
  approveAndActivateCampaign,
  createDraftCampaign,
  loginAs,
  logout,
} from '../src/helpers';

test.describe('Email Distribution & AWS SES Delivery', () => {
  test('Send real campaign email to dalavoymanoj@gmail.com via AWS SES and verify delivery stats', async ({
    page,
  }) => {
    const runId = Date.now();
    const targetEmail = process.env.TEST_RECIPIENT_EMAIL || 'dalavoymanoj@gmail.com';
    const targetPhone = `+919${String(runId).slice(-9)}`;

    await loginAs(page, USERS.campaignManager1);
    const detailPanel = page.getByRole('region', { name: 'Campaign Details' });
    const confirmDialog = page.getByRole('dialog', {
      name: 'Confirm Campaign Email Distribution',
    });

    // Search for LF-HLT-2026-723 (which already has dalavoymanoj@gmail.com as PENDING from earlier run);
    // otherwise create a fresh ACTIVE campaign and upload the CSV recipient.
    const searchInput = page.getByPlaceholder('Search by name or code');
    if (await searchInput.isVisible()) {
      await searchInput.fill('LF-HLT-2026-723');
      await page.getByRole('button', { name: 'Search' }).click();
    }

    const existingRow = page.locator('tr', { hasText: 'LF-HLT-2026-723' });
    let campaignReadyToSend = false;

    try {
      await existingRow.first().waitFor({ state: 'visible', timeout: 5000 });
      await existingRow.first().getByRole('button', { name: 'View' }).click();
      const sendBtn = detailPanel.getByRole('button', { name: 'Send Campaign' });
      if (await sendBtn.isEnabled()) {
        campaignReadyToSend = true;
      }
    } catch {
      campaignReadyToSend = false;
    }

    if (!campaignReadyToSend && (await searchInput.isVisible())) {
      await searchInput.fill('');
      await page.getByRole('button', { name: 'Search' }).click();
    }

    if (!campaignReadyToSend) {
      const campaignName = `E2E SES Email ${runId}`;
      await createDraftCampaign(page, {
        name: campaignName,
        product: 'HEALTH',
        budget: '300000',
        description: 'Automated Playwright E2E campaign verifying live AWS SES email delivery.',
      });
      await approveAndActivateCampaign(page, campaignName);

      await logout(page);
      await loginAs(page, USERS.campaignManager1);
      await page.locator('tr', { hasText: campaignName }).getByRole('button', { name: 'View' }).click();

      const csvContent = [
        'full_name,email,phone,age,state,postal_code',
        `Manoj Dalavoy,${targetEmail},${targetPhone},32,MH,400001`,
      ].join('\n');

      await page.locator('#csv-upload-input').setInputFiles({
        name: `ses-recipient-${runId}.csv`,
        mimeType: 'text/csv',
        buffer: Buffer.from(csvContent, 'utf-8'),
      });
      await page.getByRole('button', { name: 'Upload & Validate CSV' }).click();

      const importPanel = page.getByRole('region', { name: 'Contact CSV Import & Validation' });
      await expect(importPanel).toContainText('1 accepted, 0 rejected, 0 duplicate');
    }

    // Trigger Send Campaign and verify API EmailDistributionResult
    await detailPanel.getByRole('button', { name: 'Send Campaign' }).click();
    await expect(confirmDialog).toBeVisible();

    const sendResponsePromise = page.waitForResponse(
      (res) => res.url().includes('/send') && res.request().method() === 'POST',
    );
    await confirmDialog.getByRole('button', { name: 'Confirm Send' }).click();
    const sendResponse = await sendResponsePromise;

    expect(sendResponse.ok()).toBeTruthy();
    const sendResult = (await sendResponse.json()) as {
      campaignId: number;
      eligibleCount: number;
      sentCount: number;
      failedCount: number;
    };

    expect(sendResult.eligibleCount).toBe(1);
    expect(sendResult.sentCount).toBe(1);
    expect(sendResult.failedCount).toBe(0);
    await expect(confirmDialog).toBeHidden();

    // Re-sending the same campaign does not duplicate-send to the already-sent recipient
    await detailPanel.getByRole('button', { name: 'Send Campaign' }).click();
    await expect(confirmDialog).toBeVisible();
    const secondSendPromise = page.waitForResponse(
      (res) => res.url().includes('/send') && res.request().method() === 'POST',
    );
    await confirmDialog.getByRole('button', { name: 'Confirm Send' }).click();
    const secondSendRes = await secondSendPromise;
    expect(secondSendRes.ok()).toBeTruthy();
    const secondResult = (await secondSendRes.json()) as {
      eligibleCount: number;
      sentCount: number;
      failedCount: number;
    };
    expect(secondResult.eligibleCount).toBe(0);
    expect(secondResult.sentCount).toBe(0);
    expect(secondResult.failedCount).toBe(0);
  });
});
