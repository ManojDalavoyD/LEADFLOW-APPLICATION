import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../auth/AuthContext';
import AppRouter from '../../routes/AppRouter';
import * as authApi from '../../api/authApi';
import * as usersApi from '../../api/usersApi';

vi.mock('../../api/authApi', () => ({
  loginApi: vi.fn(),
  fetchCurrentUserApi: vi.fn(),
  changePasswordApi: vi.fn(),
}));

vi.mock('../../api/usersApi', () => ({
  fetchUsersApi: vi.fn(),
  createUserApi: vi.fn(),
  updateUserStatusApi: vi.fn(),
}));

describe('AdminUsersPage & MarketingTeamPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('allows Admin to view users, create Underwriter, and toggle status', async () => {
    const user = userEvent.setup();
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    window.sessionStorage.setItem('leadflow_session_token', 'admin-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 1,
      fullName: 'LeadFlow Admin',
      email: 'admin@leadflow.local',
      role: 'ADMIN',
      active: true,
    });

    usersApi.fetchUsersApi.mockResolvedValue({
      items: [
        {
          id: 1,
          fullName: 'LeadFlow Admin',
          email: 'admin@leadflow.local',
          role: 'ADMIN',
          active: true,
          managerName: null,
        },
        {
          id: 2,
          fullName: 'Maya MM',
          email: 'marketing.manager@leadflow.local',
          role: 'MARKETING_MANAGER',
          active: true,
          managerName: null,
        },
      ],
      page: 0,
      size: 10,
      totalItems: 2,
      totalPages: 1,
    });

    usersApi.createUserApi.mockResolvedValueOnce({
      id: 9,
      fullName: 'New Underwriter',
      email: 'uw.new@leadflow.local',
      role: 'UNDERWRITER',
      active: true,
    });

    usersApi.updateUserStatusApi.mockResolvedValueOnce({
      id: 2,
      active: false,
    });

    render(
      <MemoryRouter initialEntries={['/admin/users']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Admin User Management')).toBeInTheDocument();
    expect(screen.getByText('marketing.manager@leadflow.local')).toBeInTheDocument();

    const roleSelect = screen.getByLabelText('Role');
    expect(roleSelect.querySelectorAll('option')).toHaveLength(2);

    await user.type(screen.getByLabelText('Full Name'), 'New Underwriter');
    await user.type(screen.getByLabelText('Work Email'), 'uw.new@leadflow.local');
    await user.type(screen.getByLabelText('Temporary Password'), 'Password@123');
    await user.selectOptions(roleSelect, 'UNDERWRITER');
    await user.click(screen.getByRole('button', { name: 'Create Employee' }));

    await waitFor(() => {
      expect(usersApi.createUserApi).toHaveBeenCalledWith(
        expect.objectContaining({ email: 'uw.new@leadflow.local', role: 'UNDERWRITER' })
      );
    });

    const deactivateButtons = screen.getAllByRole('button', { name: 'Deactivate' });
    expect(deactivateButtons[0]).toBeDisabled();
    await user.click(deactivateButtons[1]);

    await waitFor(() => {
      expect(usersApi.updateUserStatusApi).toHaveBeenCalledWith(2, false);
    });
  });

  it('restricts Marketing Manager creation options to Campaign Manager and Sales Agent', async () => {
    window.sessionStorage.setItem('leadflow_session_token', 'mm-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 2,
      fullName: 'Maya MM',
      email: 'marketing.manager@leadflow.local',
      role: 'MARKETING_MANAGER',
      active: true,
    });

    usersApi.fetchUsersApi.mockResolvedValue({
      items: [],
      page: 0,
      size: 10,
      totalItems: 0,
      totalPages: 0,
    });

    render(
      <MemoryRouter initialEntries={['/marketing/team']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Marketing Department Team')).toBeInTheDocument();
    const roleOptions = Array.from(screen.getByLabelText('Role').querySelectorAll('option')).map(
      (o) => o.value
    );
    expect(roleOptions).toEqual(['CAMPAIGN_MANAGER', 'SALES_AGENT']);
  });
});
