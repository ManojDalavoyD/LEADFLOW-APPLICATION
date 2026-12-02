import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../auth/AuthContext';
import AppRouter from '../../routes/AppRouter';
import * as authApi from '../../api/authApi';

vi.mock('../../api/authApi', () => ({
  loginApi: vi.fn(),
  fetchCurrentUserApi: vi.fn(),
  changePasswordApi: vi.fn(),
}));

vi.mock('../../api/campaignsApi', () => ({
  fetchProductsApi: vi.fn().mockResolvedValue([]),
  fetchCampaignsApi: vi.fn().mockResolvedValue({ items: [], page: 0, totalPages: 0, totalItems: 0 }),
  fetchCampaignByIdApi: vi.fn(),
  createCampaignApi: vi.fn(),
  updateCampaignApi: vi.fn(),
  fetchCampaignImportsApi: vi.fn().mockResolvedValue([]),
  fetchCampaignEmailStatsApi: vi.fn().mockResolvedValue(null),
  fetchCampaignRelationshipsApi: vi.fn().mockResolvedValue(null),
  fetchAssignedCampaignsApi: vi.fn().mockResolvedValue([]),
}));

vi.mock('../../api/healthApi', () => ({
  fetchBackendHealth: vi.fn().mockResolvedValue({ status: 'UP' }),
}));

describe('LoginPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('validates empty login fields client-side', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByText('Please enter a valid work email')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(authApi.loginApi).not.toHaveBeenCalled();
  });

  it('displays server error on invalid credentials or inactive account', async () => {
    const user = userEvent.setup();
    authApi.loginApi.mockRejectedValueOnce({
      response: { data: { message: 'Account is inactive' } },
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('Work Email'), 'inactive@leadflow.local');
    await user.type(screen.getByLabelText('Password'), 'LeadFlow@123');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Account is inactive');
    });
  });

  it.each([
    ['ADMIN', 'Admin Dashboard', 'Admin Dashboard', 4],
    ['MARKETING_MANAGER', 'Marketing Dashboard', 'Marketing Dashboard', 5],
    ['CAMPAIGN_MANAGER', 'Campaign Management', 'Campaigns', 2],
    ['SALES_AGENT', 'Sales Agent Workspace', 'My Leads', 2],
    ['UNDERWRITER', 'Underwriting Queue', 'Underwriting Queue', 2],
  ])('redirects %s to its role workspace and shows only its nav links', async (role, expectedHeading, expectedNav, expectedLinkCount) => {
    const user = userEvent.setup();
    authApi.loginApi.mockResolvedValueOnce({
      token: 'jwt-token-value',
      expiresIn: 3600,
      user: {
        id: 1,
        fullName: `${role} User`,
        email: `${role.toLowerCase()}@leadflow.local`,
        role,
        active: true,
      },
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('Work Email'), `${role.toLowerCase()}@leadflow.local`);
    await user.type(screen.getByLabelText('Password'), 'LeadFlow@123');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByRole('heading', { name: expectedHeading })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: expectedNav })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Profile & Password' })).toBeInTheDocument();
    const analyticsAndSettingsLinks = role === 'ADMIN' ? 2 : 1;
    expect(screen.getAllByRole('link')).toHaveLength(expectedLinkCount + analyticsAndSettingsLinks + 1);
  });
});
