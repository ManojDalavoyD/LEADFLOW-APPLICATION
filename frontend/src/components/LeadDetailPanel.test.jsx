import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as quotesApi from '../api/quotesApi';
import LeadDetailPanel from './LeadDetailPanel';

vi.mock('../api/quotesApi', () => ({
  fetchLeadQuotesApi: vi.fn(),
  createQuoteApi: vi.fn(),
}));

describe('LeadDetailPanel quotes', () => {
  const sampleLead = {
    id: 11,
    contactName: 'Asha Rao',
    contactEmail: 'asha@example.com',
    contactPhone: '9876543210',
    contactAge: 34,
    productCode: 'HEALTH',
    status: 'CONTACTED',
    assignedAgentName: 'Agent One',
    campaignName: 'Q4 Health',
    activities: [],
  };

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('displays quote history and allows generating a new quote', async () => {
    const user = userEvent.setup();
    quotesApi.fetchLeadQuotesApi.mockResolvedValueOnce([
      {
        id: 101,
        quoteNumber: 'LFQ-H-20261202-AAAAAA',
        coverageAmount: 500000,
        calculatedPremium: 6500,
        thresholdSnapshot: 25000,
        pricingRuleVersion: 1,
        status: 'APPROVED',
        expiresAt: '2027-01-01T00:00:00Z',
      },
    ]);
    quotesApi.createQuoteApi.mockResolvedValueOnce({
      id: 102,
      quoteNumber: 'LFQ-H-20261202-BBBBBB',
      coverageAmount: 1500000,
      calculatedPremium: 28000,
      thresholdSnapshot: 25000,
      pricingRuleVersion: 1,
      status: 'PENDING_UNDERWRITING',
      expiresAt: '2027-01-01T00:00:00Z',
    });
    const onLeadUpdated = vi.fn();

    render(<LeadDetailPanel lead={sampleLead} canManage onLeadUpdated={onLeadUpdated} />);

    expect(await screen.findByText('LFQ-H-20261202-AAAAAA')).toBeInTheDocument();

    const coverageInput = screen.getByLabelText('Coverage Amount');
    await user.clear(coverageInput);
    await user.type(coverageInput, '1500000');
    await user.click(screen.getByRole('button', { name: 'Generate Quote' }));

    await waitFor(() => {
      expect(quotesApi.createQuoteApi).toHaveBeenCalledWith(11, {
        coverageAmount: 1500000,
        customerAge: 34,
      });
    });

    expect(await screen.findByText('LFQ-H-20261202-BBBBBB')).toBeInTheDocument();
    expect(onLeadUpdated).toHaveBeenCalledWith(expect.objectContaining({ status: 'QUOTED' }));
  });
});
