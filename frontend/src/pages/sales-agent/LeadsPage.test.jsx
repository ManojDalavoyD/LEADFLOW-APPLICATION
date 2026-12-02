import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import LeadsPage from './LeadsPage';
import * as leadsApi from '../../api/leadsApi';
import { useAuth } from '../../hooks/useAuth';

vi.mock('../../api/leadsApi', () => ({
  fetchLeadsApi: vi.fn(),
  fetchLeadByIdApi: vi.fn(),
  updateLeadStatusApi: vi.fn(),
  addLeadActivityApi: vi.fn(),
}));

vi.mock('../../hooks/useAuth', () => ({
  useAuth: vi.fn(),
}));

const sampleLead = {
  id: 101,
  status: 'NEW',
  source: 'CAMPAIGN_RESPONSE',
  contactId: 50,
  contactName: 'Asha Nair',
  contactEmail: 'asha@example.com',
  contactPhone: '+919876501001',
  contactAge: 32,
  contactStateCode: 'KA',
  contactPostalCode: '560001',
  campaignId: 70,
  campaignCode: 'LF-HLT-2026-601',
  campaignName: 'Health Shield Q2',
  productId: 1,
  productCode: 'HEALTH',
  productName: 'Health Shield Insurance',
  assignedAgentId: 5,
  assignedAgentName: 'Agent One',
  assignedAgentEmail: 'agent1@leadflow.local',
};

describe('LeadsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders Sales Agent leads table, supports status filter and search, and loads lead details', async () => {
    useAuth.mockReturnValue({
      user: { id: 5, fullName: 'Agent One', role: 'SALES_AGENT' },
    });
    leadsApi.fetchLeadsApi.mockResolvedValue({
      items: [sampleLead],
      page: 0,
      size: 10,
      totalItems: 1,
      totalPages: 1,
    });
    leadsApi.fetchLeadByIdApi.mockResolvedValue({
      ...sampleLead,
      activities: [
        {
          id: 1,
          activityType: 'LEAD_CREATED',
          description: 'Lead created from campaign response',
        },
      ],
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <LeadsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Sales Agent Workspace')).toBeInTheDocument();
    expect(await screen.findByText('Asha Nair')).toBeInTheDocument();
    expect(screen.getByText('LF-HLT-2026-601')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Status'), 'CONTACTED');
    await waitFor(() => {
      expect(leadsApi.fetchLeadsApi).toHaveBeenCalledWith(
        expect.objectContaining({ status: 'CONTACTED', page: 0, size: 10 })
      );
    });

    await user.type(screen.getByLabelText('Search Leads'), 'Asha');
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    await waitFor(() => {
      expect(leadsApi.fetchLeadsApi).toHaveBeenCalledWith(
        expect.objectContaining({ search: 'Asha' })
      );
    });

    await user.click(screen.getByRole('button', { name: 'View Details' }));
    expect(await screen.findByText(/Lead #101 — Asha Nair/)).toBeInTheDocument();
    expect(screen.getByText(/Lead created from campaign response/)).toBeInTheDocument();
  });

  it('renders unassigned leads exception list for Admin and Marketing Manager', async () => {
    useAuth.mockReturnValue({
      user: { id: 1, fullName: 'LeadFlow Admin', role: 'ADMIN' },
    });
    const unassignedLead = {
      ...sampleLead,
      id: 102,
      contactName: 'Vikram Rao',
      assignedAgentId: null,
      assignedAgentName: null,
    };

    leadsApi.fetchLeadsApi
      .mockResolvedValueOnce({
        items: [sampleLead, unassignedLead],
        page: 0,
        size: 10,
        totalItems: 2,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        items: [unassignedLead],
        page: 0,
        size: 5,
        totalItems: 1,
        totalPages: 1,
      });

    render(
      <MemoryRouter>
        <LeadsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Leads & Exception Overview')).toBeInTheDocument();
    expect(await screen.findByText('Unassigned Leads Exception List (1)')).toBeInTheDocument();
    expect(screen.getAllByText('Vikram Rao').length).toBeGreaterThanOrEqual(1);
  });

  it('logs follow-up activity and enforces mandatory lost reason when marking LOST', async () => {
    useAuth.mockReturnValue({
      user: { id: 5, fullName: 'Agent One', role: 'SALES_AGENT' },
    });
    leadsApi.fetchLeadsApi.mockResolvedValue({
      items: [sampleLead],
      page: 0,
      size: 10,
      totalItems: 1,
      totalPages: 1,
    });
    leadsApi.fetchLeadByIdApi.mockResolvedValue({
      ...sampleLead,
      activities: [
        {
          id: 1,
          activityType: 'LEAD_CREATED',
          description: 'Lead created from campaign response',
        },
      ],
    });
    leadsApi.addLeadActivityApi.mockResolvedValue({
      id: 2,
      activityType: 'FOLLOW_UP',
      description: 'Called customer to schedule follow-up',
      createdByName: 'Agent One',
    });
    leadsApi.updateLeadStatusApi.mockResolvedValue({
      ...sampleLead,
      status: 'LOST',
      lostReason: 'Budget mismatch',
      activities: [
        {
          id: 1,
          activityType: 'LEAD_CREATED',
          description: 'Lead created from campaign response',
        },
        {
          id: 2,
          activityType: 'FOLLOW_UP',
          description: 'Called customer to schedule follow-up',
          createdByName: 'Agent One',
        },
        {
          id: 3,
          activityType: 'STATUS_CHANGED',
          description: 'Status changed from NEW to LOST: Budget mismatch',
        },
      ],
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <LeadsPage />
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: 'View Details' }));
    expect(await screen.findByText('Add Follow-Up / Call / Note')).toBeInTheDocument();

    // Log a FOLLOW_UP activity
    await user.selectOptions(screen.getByLabelText('Activity Type'), 'FOLLOW_UP');
    await user.type(
      screen.getByLabelText('Notes / Outcome'),
      'Called customer to schedule follow-up'
    );
    await user.click(screen.getByRole('button', { name: 'Log Activity' }));

    await waitFor(() => {
      expect(leadsApi.addLeadActivityApi).toHaveBeenCalledWith(101, {
        activityType: 'FOLLOW_UP',
        description: 'Called customer to schedule follow-up',
      });
    });
    expect(
      await screen.findByText(/Called customer to schedule follow-up/)
    ).toBeInTheDocument();

    // Attempt LOST without reason
    await user.selectOptions(screen.getByLabelText('New Status'), 'LOST');
    await user.click(screen.getByRole('button', { name: 'Update Status' }));
    expect(
      await screen.findByText('A lost reason is required when marking a lead as LOST.')
    ).toBeInTheDocument();
    expect(leadsApi.updateLeadStatusApi).not.toHaveBeenCalled();

    // Provide lost reason and submit
    await user.type(screen.getByLabelText('Lost Reason (Required)'), 'Budget mismatch');
    await user.click(screen.getByRole('button', { name: 'Update Status' }));

    await waitFor(() => {
      expect(leadsApi.updateLeadStatusApi).toHaveBeenCalledWith(101, {
        status: 'LOST',
        lostReason: 'Budget mismatch',
      });
    });
    expect(await screen.findByText(/Lost Reason: Budget mismatch/)).toBeInTheDocument();
  });
});
