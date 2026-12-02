import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import HomePage from './HomePage';
import * as healthApi from '../../api/healthApi';
import * as publicCampaignApi from '../../api/publicCampaignApi';

vi.mock('../../api/healthApi', () => ({
  fetchBackendHealth: vi.fn(),
}));

vi.mock('../../api/publicCampaignApi', () => ({
  fetchPublicActiveCampaignsApi: vi.fn(),
  submitPublicCampaignInquiryApi: vi.fn(),
}));

describe('HomePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    publicCampaignApi.fetchPublicActiveCampaignsApi.mockResolvedValue([]);
  });

  it('renders LeadFlow product overview and UP health status', async () => {
    healthApi.fetchBackendHealth.mockResolvedValueOnce({ status: 'UP' });

    render(
      <MemoryRouter>
        <HomePage />
      </MemoryRouter>
    );

    expect(screen.getByText('LeadFlow Insurance Platform')).toBeInTheDocument();
    expect(screen.getByText('Health Insurance')).toBeInTheDocument();
    expect(screen.getByText('Motor Insurance')).toBeInTheDocument();
    expect(screen.getByText('Life Insurance')).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Backend status: UP')).toBeInTheDocument();
    });
  });

  it('shows safe error alert when backend health check fails', async () => {
    healthApi.fetchBackendHealth.mockRejectedValueOnce(new Error('Network Error'));

    render(
      <MemoryRouter>
        <HomePage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Network Error')).toBeInTheDocument();
    });
  });

  it('renders running campaigns as cards and submits customer inquiry', async () => {
    const user = userEvent.setup();
    healthApi.fetchBackendHealth.mockResolvedValueOnce({ status: 'UP' });
    publicCampaignApi.fetchPublicActiveCampaignsApi.mockResolvedValueOnce([
      {
        campaignCode: 'LF-HLT-2026-999',
        name: 'Summer Health Shield',
        productCode: 'HEALTH',
        productName: 'Health Shield Insurance',
        description: 'Comprehensive family health plan.',
        startDate: '2026-01-01',
        endDate: '2026-12-31',
      },
    ]);
    publicCampaignApi.submitPublicCampaignInquiryApi.mockResolvedValueOnce({
      campaignCode: 'LF-HLT-2026-999',
      alreadyResponded: false,
      message: 'Thank you! Your inquiry has been received.',
    });

    render(
      <MemoryRouter>
        <HomePage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Summer Health Shield')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Request Quote' }));
    await user.type(screen.getByLabelText('Full Name'), 'Riya Sharma');
    await user.type(screen.getByLabelText('Email Address'), 'riya@example.com');
    await user.type(screen.getByLabelText('Mobile Number'), '+919876543210');
    await user.type(screen.getByLabelText('Age'), '34');
    await user.type(screen.getByLabelText('Desired Coverage (INR)'), '500000');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Submit Inquiry' }));

    await waitFor(() => {
      expect(screen.getByText('Thank you! Your inquiry has been received.')).toBeInTheDocument();
    });
    expect(publicCampaignApi.submitPublicCampaignInquiryApi).toHaveBeenCalledWith(
      'LF-HLT-2026-999',
      {
        fullName: 'Riya Sharma',
        email: 'riya@example.com',
        phone: '+919876543210',
        age: 34,
        coverageAmount: 500000,
        consentGiven: true,
      }
    );
  });
});
