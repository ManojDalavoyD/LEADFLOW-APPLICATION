import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../auth/AuthContext';
import AppRouter from '../../routes/AppRouter';
import * as publicCampaignApi from '../../api/publicCampaignApi';

vi.mock('../../api/publicCampaignApi', () => ({
  resolveCampaignLinkApi: vi.fn(),
  submitCampaignResponseApi: vi.fn(),
}));

describe('CampaignResponsePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows error screen when access key is missing', async () => {
    render(
      <MemoryRouter initialEntries={['/c/LF-HLT-2026-001']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Link Unavailable')).toBeInTheDocument();
    expect(screen.getByText('This campaign link is missing a valid access key.')).toBeInTheDocument();
    expect(publicCampaignApi.resolveCampaignLinkApi).not.toHaveBeenCalled();
  });

  it('shows error screen when token is expired or invalid', async () => {
    publicCampaignApi.resolveCampaignLinkApi.mockRejectedValueOnce({
      response: { data: { message: 'This campaign link has expired' } },
    });

    render(
      <MemoryRouter initialEntries={['/c/LF-HLT-2026-001?key=expired-token']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Link Unavailable')).toBeInTheDocument();
    expect(screen.getByText('This campaign link has expired')).toBeInTheDocument();
  });

  it('enforces mandatory consent and submits customer response without login', async () => {
    const user = userEvent.setup();
    publicCampaignApi.resolveCampaignLinkApi.mockResolvedValueOnce({
      campaignCode: 'LF-HLT-2026-001',
      campaignName: 'Health Shield Q2',
      productCode: 'HEALTH',
      productName: 'Health Shield Insurance',
      description: 'Comprehensive family health plan',
      prefillName: 'Asha Nair',
      prefillEmail: 'asha@example.com',
      alreadyResponded: false,
    });
    publicCampaignApi.submitCampaignResponseApi.mockResolvedValueOnce({
      message: 'Thank you! Your inquiry has been received.',
    });

    render(
      <MemoryRouter initialEntries={['/c/LF-HLT-2026-001?key=valid-token']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Health Shield Q2')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Mobile Number'), '9876543210');
    await user.type(screen.getByLabelText('Age'), '32');
    await user.type(screen.getByLabelText('Desired Coverage (INR)'), '500000');

    // Submit without consent -> blocked
    await user.click(screen.getByRole('button', { name: 'Submit Response' }));
    expect(await screen.findByText('You must provide explicit consent before submitting')).toBeInTheDocument();
    expect(publicCampaignApi.submitCampaignResponseApi).not.toHaveBeenCalled();

    // Check consent and submit
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Submit Response' }));

    await waitFor(() => {
      expect(publicCampaignApi.submitCampaignResponseApi).toHaveBeenCalledWith(
        expect.objectContaining({
          token: 'valid-token',
          fullName: 'Asha Nair',
          email: 'asha@example.com',
          consentGiven: true,
        })
      );
    });

    expect(await screen.findByText('Thank You!')).toBeInTheDocument();
    expect(screen.getByText('Thank you! Your inquiry has been received.')).toBeInTheDocument();
  });
});
