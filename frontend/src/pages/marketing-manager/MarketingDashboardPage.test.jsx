import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as dashboardApi from '../../api/dashboardApi';
import MarketingDashboardPage from './MarketingDashboardPage';

vi.mock('../../api/dashboardApi', () => ({
  fetchMarketingManagerDashboardApi: vi.fn(),
}));

describe('MarketingDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders funnel KPI cards, calculated rates, and agent performance table', async () => {
    dashboardApi.fetchMarketingManagerDashboardApi.mockResolvedValueOnce({
      totalCampaigns: 6,
      pendingApprovals: 2,
      contactsImported: 200,
      emailsSent: 180,
      emailsDelivered: 171,
      emailsBounced: 9,
      uniqueClicks: 50,
      validResponses: 40,
      totalLeads: 36,
      totalQuotes: 20,
      totalConversions: 9,
      deliveryRate: 95,
      bounceRate: 5,
      uniqueClickRate: 29.24,
      responseRate: 20,
      leadGenerationRate: 90,
      conversionRate: 25,
      agentPerformance: [
        {
          agentId: 10,
          agentName: 'Priya Sharma',
          assignedLeads: 18,
          convertedLeads: 6,
          conversionRate: 33.33,
        },
      ],
    });

    render(<MarketingDashboardPage />);

    expect(await screen.findByText('Marketing Dashboard')).toBeInTheDocument();
    expect(screen.getByText('95%')).toBeInTheDocument();
    expect(screen.getByText('29.24%')).toBeInTheDocument();
    expect(screen.getByText('Priya Sharma')).toBeInTheDocument();
    expect(screen.getByText('33.33%')).toBeInTheDocument();
  });
});
