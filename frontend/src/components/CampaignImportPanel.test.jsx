import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import CampaignImportPanel from './CampaignImportPanel';
import * as campaignsApi from '../api/campaignsApi';

vi.mock('../api/campaignsApi', () => ({
  fetchCampaignImportsApi: vi.fn(),
  uploadCampaignCsvApi: vi.fn(),
  downloadImportReportCsvApi: vi.fn(),
}));

describe('CampaignImportPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.URL.createObjectURL = vi.fn(() => 'blob:mock-url');
    window.URL.revokeObjectURL = vi.fn();
  });

  it('uploads CSV, displays summary cards and row-level report, and downloads reports', async () => {
    const user = userEvent.setup();
    const importRecord = {
      id: 77,
      campaignId: 10,
      originalFileName: 'contacts.csv',
      totalRows: 3,
      acceptedCount: 1,
      rejectedCount: 1,
      duplicateCount: 1,
      importStatus: 'COMPLETED',
      createdAt: '2026-12-01T10:00:00Z',
      validationReport: {
        rows: [
          {
            rowNumber: 2,
            fullName: 'Aarav Sharma',
            email: 'aarav@example.com',
            status: 'ACCEPTED',
            errorCode: '',
            reason: 'Accepted and linked to campaign',
          },
          {
            rowNumber: 3,
            fullName: 'Bad Row',
            email: 'not-an-email',
            status: 'REJECTED',
            errorCode: 'INVALID_EMAIL',
            reason: 'Email format is invalid',
          },
          {
            rowNumber: 4,
            fullName: 'Aarav Dup',
            email: 'aarav@example.com',
            status: 'DUPLICATE',
            errorCode: 'DUPLICATE_IN_FILE',
            reason: 'Duplicate normalized email or phone within uploaded CSV',
          },
        ],
      },
    };

    campaignsApi.fetchCampaignImportsApi
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([importRecord]);
    campaignsApi.uploadCampaignCsvApi.mockResolvedValueOnce(importRecord);
    campaignsApi.downloadImportReportCsvApi.mockResolvedValue(new Blob(['csv'], { type: 'text/csv' }));

    render(<CampaignImportPanel campaignId={10} canUpload />);

    expect(await screen.findByText('No CSV imports have been uploaded for this campaign yet.')).toBeInTheDocument();

    // Sample CSV download
    await user.click(screen.getByRole('button', { name: 'Download Sample CSV' }));
    expect(window.URL.createObjectURL).toHaveBeenCalled();

    // Upload CSV
    const file = new File(['full_name,email,phone,age,state,postal_code\n'], 'contacts.csv', { type: 'text/csv' });
    await user.upload(screen.getByLabelText('Upload Contact CSV'), file);
    await user.click(screen.getByRole('button', { name: 'Upload & Validate CSV' }));

    await waitFor(() => {
      expect(campaignsApi.uploadCampaignCsvApi).toHaveBeenCalledWith(10, file);
    });

    expect(await screen.findByText('Aarav Sharma')).toBeInTheDocument();
    expect(screen.getByText('INVALID_EMAIL: Email format is invalid')).toBeInTheDocument();
    expect(screen.getByText('DUPLICATE_IN_FILE: Duplicate normalized email or phone within uploaded CSV')).toBeInTheDocument();

    // Download full & rejected reports
    await user.click(screen.getByRole('button', { name: 'Download Complete Report' }));
    await waitFor(() => {
      expect(campaignsApi.downloadImportReportCsvApi).toHaveBeenCalledWith(77, false);
    });

    await user.click(screen.getByRole('button', { name: 'Download Rejected / Duplicate Report' }));
    await waitFor(() => {
      expect(campaignsApi.downloadImportReportCsvApi).toHaveBeenCalledWith(77, true);
    });
  });
});
