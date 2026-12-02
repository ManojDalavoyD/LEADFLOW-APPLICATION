import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as dashboardApi from '../../api/dashboardApi';
import * as underwritingApi from '../../api/underwritingApi';
import UnderwritingQueuePage from './UnderwritingQueuePage';

vi.mock('../../api/dashboardApi', () => ({
  fetchUnderwriterDashboardApi: vi.fn(),
}));

vi.mock('../../api/underwritingApi', () => ({
  fetchUnderwritingQueueApi: vi.fn(),
  submitUnderwritingDecisionApi: vi.fn(),
}));

describe('UnderwritingQueuePage', () => {
  const sampleItem = {
    quote: {
      id: 77,
      quoteNumber: 'LFQ-L-20261202-XYZ123',
      productCode: 'LIFE',
      productName: 'Life Secure Term Plan',
      customerAgeSnapshot: 52,
      coverageAmount: 8000000,
      basePremium: 12500,
      ageFactor: 1.55,
      coverageFactor: 1.6,
      calculatedPremium: 31000,
      thresholdSnapshot: 30000,
      pricingRuleVersion: 1,
      status: 'PENDING_UNDERWRITING',
      expiresAt: '2027-01-01T00:00:00Z',
    },
    contactName: 'Vikram Nair',
    assignedAgentName: 'Agent One',
    reviews: [],
  };

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('requires mandatory reason for rejection and submits decision', async () => {
    const user = userEvent.setup();
    underwritingApi.fetchUnderwritingQueueApi
      .mockResolvedValueOnce([sampleItem])
      .mockResolvedValueOnce([]);
    dashboardApi.fetchUnderwriterDashboardApi.mockResolvedValue({
      pendingUnderwritingCount: 1,
      approvedQuotesCount: 4,
      rejectedQuotesCount: 2,
      reviewHistory: [
        {
          id: 5,
          quoteId: 70,
          quoteNumber: 'LFQ-H-20261201-HIST01',
          productCode: 'HEALTH',
          contactName: 'Meera Joshi',
          underwriterName: 'UW One',
          decision: 'APPROVED',
          reason: 'Standard risk',
          reviewedAt: '2026-12-01T12:00:00Z',
        },
      ],
    });
    underwritingApi.submitUnderwritingDecisionApi.mockResolvedValueOnce({
      id: 9,
      quoteId: 77,
      decision: 'REJECTED',
      reason: 'High sum assured risk',
    });

    render(<UnderwritingQueuePage />);

    expect(await screen.findByText('LFQ-L-20261202-XYZ123')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Review' }));

    await user.click(screen.getByRole('button', { name: 'Reject Quote' }));
    expect(
      await screen.findByText('A decision reason is required when rejecting a quote.'),
    ).toBeInTheDocument();
    expect(underwritingApi.submitUnderwritingDecisionApi).not.toHaveBeenCalled();

    await user.type(
      screen.getByLabelText('Decision Reason (required for rejection)'),
      'High sum assured risk',
    );
    await user.click(screen.getByRole('button', { name: 'Reject Quote' }));

    await waitFor(() => {
      expect(underwritingApi.submitUnderwritingDecisionApi).toHaveBeenCalledWith(77, {
        decision: 'REJECTED',
        reason: 'High sum assured risk',
      });
    });

    expect(
      await screen.findByText('No quotes are currently pending underwriting review.'),
    ).toBeInTheDocument();
    expect(screen.getByText('Pending Underwriting')).toBeInTheDocument();
    expect(screen.getByText('LFQ-H-20261201-HIST01')).toBeInTheDocument();
  });
});
