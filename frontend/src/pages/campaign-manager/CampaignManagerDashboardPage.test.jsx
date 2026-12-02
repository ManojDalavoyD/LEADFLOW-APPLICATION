import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as dashboardApi from '../../api/dashboardApi';
import CampaignManagerDashboardPage from './CampaignManagerDashboardPage';

vi.mock('../../api/dashboardApi', () => ({
  fetchCampaignManagerDashboardApi: vi.fn(),
}));

describe('CampaignManagerDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders own-campaign KPIs, campaign breakdown, and agent performance', async () => {
    dashboardApi.fetchCampaignManagerDashboardApi.mockResolvedValueOnce({
      totalCampaigns: 2,
      csvAcceptedCount: 90,
      csvRejectedCount: 5,
      csvDuplicateCount: 3,
      emailsSent: 85,
      emailsDelivered: 80,
      emailsBounced: 5,
      uniqueClicks: 30,
      validResponses: 22,
      totalLeads: 18,
      totalQuotes: 10,
      totalConversions: 4,
      campaigns: [
        {
          id: 1,
          campaignCode: 'CAMP-H1',
          name: 'Health Drive',
          productCode: 'HEALTH',
          status: 'ACTIVE',
          csvAccepted: 90,
          csvRejected: 5,
          csvDuplicate: 3,
          emailsSent: 85,
          emailsDelivered: 80,
          emailsBounced: 5,
          uniqueClicks: 30,
          validResponses: 22,
          leads: 18,
          quotes: 10,
          conversions: 4,
        },
      ],
      agentPerformance: [
        {
          agentId: 8,
          agentName: 'Rohan Verma',
          assignedLeads: 12,
          convertedLeads: 3,
          conversionRate: 25,
        },
      ],
    });

    render(<CampaignManagerDashboardPage />);

    expect(await screen.findByText('Campaign Manager Dashboard')).toBeInTheDocument();
    expect(screen.getByText('Health Drive')).toBeInTheDocument();
    expect(screen.getByText('90/5/3')).toBeInTheDocument();
    expect(screen.getByText('Rohan Verma')).toBeInTheDocument();
    expect(screen.getByText('25%')).toBeInTheDocument();
  });
});
