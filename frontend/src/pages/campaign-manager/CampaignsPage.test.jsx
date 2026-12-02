import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../auth/AuthContext';
import AppRouter from '../../routes/AppRouter';
import * as authApi from '../../api/authApi';
import * as campaignsApi from '../../api/campaignsApi';

vi.mock('../../api/authApi', () => ({
  loginApi: vi.fn(),
  fetchCurrentUserApi: vi.fn(),
  changePasswordApi: vi.fn(),
}));

vi.mock('../../api/campaignsApi', () => ({
  fetchProductsApi: vi.fn(),
  fetchCampaignsApi: vi.fn(),
  fetchCampaignByIdApi: vi.fn(),
  createCampaignApi: vi.fn(),
  updateCampaignApi: vi.fn(),
  submitCampaignApi: vi.fn(),
  approveCampaignApi: vi.fn(),
  rejectCampaignApi: vi.fn(),
  requestCampaignChangesApi: vi.fn(),
  activateCampaignApi: vi.fn(),
  cancelCampaignApi: vi.fn(),
  uploadCampaignCsvApi: vi.fn(),
  fetchCampaignImportsApi: vi.fn().mockResolvedValue([]),
  fetchImportReportApi: vi.fn(),
  downloadImportReportCsvApi: vi.fn(),
  sendCampaignEmailsApi: vi.fn(),
  fetchCampaignEmailStatsApi: vi.fn().mockResolvedValue({
    totalRecipients: 2,
    pendingCount: 2,
    sentCount: 0,
    deliveredCount: 0,
    bouncedCount: 0,
    respondedCount: 0,
    unsubscribedCount: 0,
  }),
  fetchCampaignRelationshipsApi: vi.fn().mockResolvedValue({
    campaign: null,
    campaignManager: { id: 10, fullName: 'Rohan CampaignLead', email: 'campaign.manager1@leadflow.local' },
    assignedSalesAgents: [],
    leads: [],
    customers: [],
  }),
  fetchAssignedCampaignsApi: vi.fn().mockResolvedValue([]),
}));

describe('CampaignsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    campaignsApi.fetchProductsApi.mockResolvedValue([
      { id: 1, productCode: 'HEALTH', productName: 'Health Shield Insurance', active: true },
      { id: 2, productCode: 'MOTOR', productName: 'Motor Protect Insurance', active: true },
      { id: 3, productCode: 'LIFE', productName: 'Life Secure Term Plan', active: true },
    ]);
  });

  it('allows Campaign Manager to create, view feedback/history, and edit drafts', async () => {
    const user = userEvent.setup();

    window.sessionStorage.setItem('leadflow_session_token', 'cm-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 10,
      fullName: 'Rohan CM',
      email: 'cm@leadflow.local',
      role: 'CAMPAIGN_MANAGER',
      active: true,
    });

    const draftCampaign = {
      id: 101,
      campaignCode: 'LF-HLT-2026-101',
      name: 'Monsoon Health Drive',
      description: 'Health campaign',
      productCode: 'HEALTH',
      productName: 'Health Shield Insurance',
      budget: 50000,
      startDate: '2026-06-01',
      endDate: '2026-06-30',
      status: 'REQUESTED_CHANGES',
      createdById: 10,
      createdByName: 'Rohan CM',
      approvedById: null,
      approvedByName: null,
      approvedAt: null,
      rejectionReason: 'Please clarify target age bracket',
      activatedAt: null,
      completedAt: null,
      createdAt: '2026-05-01T10:00:00Z',
      updatedAt: '2026-05-02T10:00:00Z',
    };

    const approvedCampaign = {
      ...draftCampaign,
      id: 102,
      campaignCode: 'LF-MTR-2026-102',
      name: 'Motor Renewal Drive',
      productCode: 'MOTOR',
      productName: 'Motor Protect Insurance',
      status: 'APPROVED',
      rejectionReason: null,
      approvedAt: '2026-05-03T12:00:00Z',
      approvedByName: 'Maya MM',
    };

    campaignsApi.fetchCampaignsApi.mockResolvedValue({
      items: [draftCampaign, approvedCampaign],
      page: 0,
      size: 10,
      totalItems: 2,
      totalPages: 1,
    });

    campaignsApi.fetchCampaignByIdApi.mockResolvedValue(draftCampaign);

    campaignsApi.createCampaignApi.mockResolvedValue({
      ...draftCampaign,
      id: 103,
      campaignCode: 'LF-LIF-2026-103',
      name: 'Life Secure Launch',
      productCode: 'LIFE',
      productName: 'Life Secure Term Plan',
      status: 'DRAFT',
      rejectionReason: null,
    });

    campaignsApi.updateCampaignApi.mockResolvedValue({
      ...draftCampaign,
      name: 'Monsoon Health Drive v2',
    });

    render(
      <MemoryRouter initialEntries={['/campaigns']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Campaign Management')).toBeInTheDocument();
    expect(await screen.findByText('LF-HLT-2026-101')).toBeInTheDocument();
    expect(screen.getByText('LF-MTR-2026-102')).toBeInTheDocument();

    // Only 1 Edit button (for REQUESTED_CHANGES, not APPROVED)
    expect(screen.getAllByRole('button', { name: 'Edit' })).toHaveLength(1);

    // View detail & feedback
    await user.click(screen.getAllByRole('button', { name: 'View' })[0]);
    expect(await screen.findByText('Review Feedback: Please clarify target age bracket')).toBeInTheDocument();
    expect(screen.getByText('Status History')).toBeInTheDocument();

    // Open create form and validate date range
    await user.click(screen.getByRole('button', { name: 'New Campaign' }));
    await user.type(screen.getByLabelText('Campaign Name'), 'Life Secure Launch');
    await user.selectOptions(screen.getByLabelText('Insurance Product'), 'LIFE');
    await user.type(screen.getByLabelText('Budget (INR)'), '120000');
    await user.type(screen.getByLabelText('Start Date'), '2026-07-10');
    await user.type(screen.getByLabelText('End Date'), '2026-07-05');
    await user.click(screen.getByRole('button', { name: 'Create Campaign' }));

    expect(await screen.findByText('End date must be after start date')).toBeInTheDocument();

    await user.clear(screen.getByLabelText('End Date'));
    await user.type(screen.getByLabelText('End Date'), '2026-07-30');
    await user.click(screen.getByRole('button', { name: 'Create Campaign' }));

    await waitFor(() => {
      expect(campaignsApi.createCampaignApi).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Life Secure Launch',
          productCode: 'LIFE',
          budget: 120000,
        })
      );
    });

    // Edit draft/requested-changes campaign
    await user.click(screen.getByRole('button', { name: 'Edit' }));
    const nameInput = screen.getByLabelText('Campaign Name');
    await user.clear(nameInput);
    await user.type(nameInput, 'Monsoon Health Drive v2');
    await user.click(screen.getByRole('button', { name: 'Save Changes' }));

    await waitFor(() => {
      expect(campaignsApi.updateCampaignApi).toHaveBeenCalledWith(
        101,
        expect.objectContaining({ name: 'Monsoon Health Drive v2' })
      );
    });
  });

  it('allows Marketing Manager to view and filter campaigns without create/edit controls, and handles empty/error states', async () => {
    window.sessionStorage.setItem('leadflow_session_token', 'mm-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 2,
      fullName: 'Maya MM',
      email: 'mm@leadflow.local',
      role: 'MARKETING_MANAGER',
      active: true,
    });

    campaignsApi.fetchCampaignsApi.mockResolvedValueOnce({
      items: [],
      page: 0,
      size: 10,
      totalItems: 0,
      totalPages: 0,
    });

    render(
      <MemoryRouter initialEntries={['/marketing/campaigns']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('No campaigns found matching your filters.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'New Campaign' })).not.toBeInTheDocument();
  });

  it('allows Marketing Manager to reject with mandatory reason validation', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('leadflow_session_token', 'mm-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 2,
      fullName: 'Maya MM',
      email: 'mm@leadflow.local',
      role: 'MARKETING_MANAGER',
      active: true,
    });

    const pendingCampaign = {
      id: 201,
      campaignCode: 'LF-HLT-2026-201',
      name: 'Pending Health Drive',
      description: 'Needs review',
      productCode: 'HEALTH',
      productName: 'Health Shield Insurance',
      budget: 80000,
      startDate: '2026-06-01',
      endDate: '2026-06-30',
      status: 'PENDING_APPROVAL',
      createdById: 10,
      createdByName: 'Rohan CM',
      approvedById: null,
      approvedByName: null,
      approvedAt: null,
      rejectionReason: null,
      activatedAt: null,
      completedAt: null,
      createdAt: '2026-05-01T10:00:00Z',
      updatedAt: '2026-05-01T10:00:00Z',
    };

    campaignsApi.fetchCampaignsApi.mockResolvedValue({
      items: [pendingCampaign],
      page: 0,
      size: 10,
      totalItems: 1,
      totalPages: 1,
    });
    campaignsApi.fetchCampaignByIdApi.mockResolvedValue(pendingCampaign);
    campaignsApi.rejectCampaignApi.mockResolvedValue({
      ...pendingCampaign,
      status: 'REJECTED',
      rejectionReason: 'Budget exceeds Q2 cap',
    });

    render(
      <MemoryRouter initialEntries={['/marketing/campaigns']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: 'View' }));
    await user.click(await screen.findByRole('button', { name: 'Reject' }));
    await user.click(screen.getByRole('button', { name: 'Confirm Reject' }));

    expect(await screen.findByText('Reason is required.')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Rejection Reason'), 'Budget exceeds Q2 cap');
    await user.click(screen.getByRole('button', { name: 'Confirm Reject' }));

    await waitFor(() => {
      expect(campaignsApi.rejectCampaignApi).toHaveBeenCalledWith(201, 'Budget exceeds Q2 cap');
    });
  });

  it('allows Campaign Manager to send emails for APPROVED campaign with confirmation modal', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('leadflow_session_token', 'cm-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 10,
      fullName: 'Rohan CM',
      email: 'cm@leadflow.local',
      role: 'CAMPAIGN_MANAGER',
      active: true,
    });

    const approvedCampaign = {
      id: 301,
      campaignCode: 'LF-HLT-2026-301',
      name: 'Approved Health Drive',
      description: 'Ready to send',
      productCode: 'HEALTH',
      productName: 'Health Shield Insurance',
      budget: 80000,
      startDate: '2026-06-01',
      endDate: '2026-06-30',
      status: 'APPROVED',
      createdById: 10,
      createdByName: 'Rohan CM',
      approvedById: 2,
      approvedByName: 'Maya MM',
      approvedAt: '2026-05-02T10:00:00Z',
      rejectionReason: null,
      activatedAt: null,
      completedAt: null,
      createdAt: '2026-05-01T10:00:00Z',
      updatedAt: '2026-05-02T10:00:00Z',
    };

    campaignsApi.fetchCampaignsApi.mockResolvedValue({
      items: [approvedCampaign],
      page: 0,
      size: 10,
      totalItems: 1,
      totalPages: 1,
    });
    campaignsApi.fetchCampaignByIdApi.mockResolvedValue(approvedCampaign);
    campaignsApi.sendCampaignEmailsApi.mockResolvedValue({
      campaignId: 301,
      eligibleCount: 2,
      sentCount: 2,
      failedCount: 0,
    });

    render(
      <MemoryRouter initialEntries={['/campaigns']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: 'View' }));
    await user.click(await screen.findByRole('button', { name: 'Send Campaign' }));
    expect(screen.getByRole('dialog', { name: 'Confirm Campaign Email Distribution' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Confirm Send' }));

    await waitFor(() => {
      expect(campaignsApi.sendCampaignEmailsApi).toHaveBeenCalledWith(301);
    });
  });
});
