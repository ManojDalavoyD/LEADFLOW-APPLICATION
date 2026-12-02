import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as auditApi from '../../api/auditApi';
import * as dashboardApi from '../../api/dashboardApi';
import AdminDashboardPage from './AdminDashboardPage';

vi.mock('../../api/dashboardApi', () => ({
  fetchAdminDashboardApi: vi.fn(),
}));

vi.mock('../../api/auditApi', () => ({
  fetchAuditLogsApi: vi.fn(),
}));

describe('AdminDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    dashboardApi.fetchAdminDashboardApi.mockResolvedValue({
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
    auditApi.fetchAuditLogsApi.mockResolvedValue({
      items: [
        {
          id: 50,
          actorUserId: 1,
          actorName: 'Admin User',
          entityType: 'QUOTE',
          entityId: 77,
          action: 'UNDERWRITING_APPROVED',
          oldValues: { status: 'PENDING_UNDERWRITING' },
          newValues: { status: 'APPROVED' },
          createdAt: '2026-12-02T10:05:00Z',
        },
      ],
      page: 0,
      totalPages: 1,
      totalItems: 1,
    });
  });

  it('renders platform KPI cards, recent campaign activity, and audit log viewer', async () => {
    const user = userEvent.setup();
    render(<AdminDashboardPage />);

    expect(await screen.findByText('Total Users')).toBeInTheDocument();
    expect(screen.getByText('14')).toBeInTheDocument();
    expect(screen.getByText('12')).toBeInTheDocument();
    expect(screen.getByText('Health Shield Q4')).toBeInTheDocument();
    expect(screen.getByText('QUOTE_GENERATED')).toBeInTheDocument();
    expect(await screen.findByText('UNDERWRITING_APPROVED')).toBeInTheDocument();
    expect(screen.getByText('{"status":"PENDING_UNDERWRITING"}')).toBeInTheDocument();
    expect(screen.getByText('{"status":"APPROVED"}')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Entity Type'), 'QUOTE');
    await user.click(screen.getByRole('button', { name: 'Filter Logs' }));

    await waitFor(() => {
      expect(auditApi.fetchAuditLogsApi).toHaveBeenLastCalledWith({
        page: 0,
        size: 10,
        entityType: 'QUOTE',
      });
    });
  });
});
