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
  unsubscribeApi: vi.fn(),
}));

describe('UnsubscribePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows error when token is missing', async () => {
    render(
      <MemoryRouter initialEntries={['/unsubscribe']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('This unsubscribe link is missing a valid token.')).toBeInTheDocument();
  });

  it('confirms unsubscribe and displays success banner', async () => {
    const user = userEvent.setup();
    publicCampaignApi.unsubscribeApi.mockResolvedValueOnce({
      unsubscribed: true,
      message: 'You have been unsubscribed from future campaign emails.',
    });

    render(
      <MemoryRouter initialEntries={['/unsubscribe?token=unsub-123']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: 'Confirm Unsubscribe' }));

    await waitFor(() => {
      expect(publicCampaignApi.unsubscribeApi).toHaveBeenCalledWith('unsub-123');
    });
    expect(await screen.findByText('You have been unsubscribed from future campaign emails.')).toBeInTheDocument();
  });
});
