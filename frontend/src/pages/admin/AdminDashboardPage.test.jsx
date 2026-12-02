import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as dashboardApi from '../../api/dashboardApi';
import AdminDashboardPage from './AdminDashboardPage';

vi.mock('../../api/dashboardApi', () => ({
  fetchAdminDashboardApi: vi.fn(),
}));

describe('AdminDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders platform KPI cards and recent campaign activity', async () => {
    dashboardApi.fetchAdminDashboardApi.mockResolvedValueOnce({
      totalUsers: 14,
      activeUsers: 12,
      totalCampaigns: 5,
      totalLeads: 30,
      totalQuotes: 19,
      totalConversions: 7,
      recentCampaignActivity: [
        {
          id: 1,
          campaignId: 2,
          campaignName: 'Health Shield Q4',
          eventType: 'QUOTE_GENERATED',
          eventSource: 'QUOTE_SERVICE',
          eventReference: 'LFQ-H-20261202-AAA',
          occurredAt: '2026-12-02T10:00:00Z',
        },
      ],
    });

    render(<AdminDashboardPage />);

    expect(await screen.findByText('Total Users')).toBeInTheDocument();
    expect(screen.getByText('14')).toBeInTheDocument();
    expect(screen.getByText('12')).toBeInTheDocument();
    expect(screen.getByText('Health Shield Q4')).toBeInTheDocument();
    expect(screen.getByText('QUOTE_GENERATED')).toBeInTheDocument();
  });
});
