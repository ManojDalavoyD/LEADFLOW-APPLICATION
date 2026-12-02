import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as leadsApi from '../api/leadsApi';
import * as quotesApi from '../api/quotesApi';
import LeadDetailPanel from './LeadDetailPanel';

vi.mock('../api/leadsApi', () => ({
  addLeadActivityApi: vi.fn(),
  updateLeadStatusApi: vi.fn(),
  convertLeadApi: vi.fn(),
}));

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

  it('converts lead when clicking Convert Lead on an approved unexpired quote', async () => {
    const user = userEvent.setup();
    quotesApi.fetchLeadQuotesApi.mockResolvedValueOnce([
      {
        id: 201,
        quoteNumber: 'LFQ-H-20261202-APPROV',
        coverageAmount: 500000,
        calculatedPremium: 6500,
        thresholdSnapshot: 25000,
        pricingRuleVersion: 1,
        status: 'APPROVED',
        expired: false,
        expiresAt: '2027-01-01T00:00:00Z',
      },
    ]);
    leadsApi.convertLeadApi.mockResolvedValueOnce({
      conversionId: 10,
      leadId: 11,
      quoteId: 201,
      customerId: 55,
      customerNumber: 'LFC-20261202-XYZ999',
    });
    const onLeadUpdated = vi.fn();

    render(<LeadDetailPanel lead={sampleLead} canManage onLeadUpdated={onLeadUpdated} />);

    const convertBtn = await screen.findByRole('button', { name: 'Convert Lead' });
    await user.click(convertBtn);

    await waitFor(() => {
      expect(leadsApi.convertLeadApi).toHaveBeenCalledWith(11, 201);
    });
    expect(
      await screen.findByText('Lead converted! Customer LFC-20261202-XYZ999 created.'),
    ).toBeInTheDocument();
    expect(onLeadUpdated).toHaveBeenCalledWith(expect.objectContaining({ status: 'CONVERTED' }));
  });
});
