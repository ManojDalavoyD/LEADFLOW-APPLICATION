import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import CampaignRelationshipsPanel from './CampaignRelationshipsPanel';
import * as campaignsApi from '../api/campaignsApi';

vi.mock('../api/campaignsApi', () => ({
  fetchCampaignRelationshipsApi: vi.fn(),
}));

describe('CampaignRelationshipsPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders campaign manager, assigned sales agents, leads, and converted customers', async () => {
    campaignsApi.fetchCampaignRelationshipsApi.mockResolvedValue({
      campaignManager: { id: 4, fullName: 'Rohan CampaignLead', email: 'campaign.manager1@leadflow.local' },
      assignedSalesAgents: [
        { id: 5, fullName: 'Arjun Agent', email: 'agent1@leadflow.local', leadCount: 2, convertedCount: 1 },
      ],
      leads: [
        {
          leadId: 12,
          status: 'CONVERTED',
          contactName: 'Asha Verma',
          contactEmail: 'asha@example.com',
          assignedAgentName: 'Arjun Agent',
          customerNumber: 'CUST-1001',
        },
      ],
      customers: [
        {
          customerId: 3,
          customerNumber: 'CUST-1001',
          fullName: 'Asha Verma',
          email: 'asha@example.com',
          quoteNumber: 'LFQ-H-001',
          calculatedPremium: 17218.75,
          assignedAgentName: 'Arjun Agent',
        },
      ],
    });

    render(<CampaignRelationshipsPanel campaignId={1} />);

    await waitFor(() => {
      expect(screen.getByText('Rohan CampaignLead')).toBeInTheDocument();
    });
    expect(screen.getAllByText('Arjun Agent').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Asha Verma').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('CUST-1001').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('LFQ-H-001')).toBeInTheDocument();
  });
});
