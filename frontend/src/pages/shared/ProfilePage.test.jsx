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

vi.mock('../../api/healthApi', () => ({
  fetchBackendHealth: vi.fn().mockResolvedValue({ status: 'UP' }),
}));

describe('ProfilePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage.setItem('leadflow_session_token', 'stored-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValue({
      id: 3,
      fullName: 'Arjun Agent',
      email: 'agent1@leadflow.local',
      role: 'SALES_AGENT',
      active: true,
    });
  });

  it('validates mismatch and submits password change', async () => {
    const user = userEvent.setup();
    authApi.changePasswordApi.mockResolvedValueOnce({ success: true });

    render(
      <MemoryRouter initialEntries={['/profile']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('My Account')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Current Password'), 'LeadFlow@123');
    await user.type(screen.getByLabelText('New Password'), 'NewPass@456');
    await user.type(screen.getByLabelText('Confirm New Password'), 'Different@456');
    await user.click(screen.getByRole('button', { name: 'Update Password' }));

    expect(await screen.findByText('New passwords do not match')).toBeInTheDocument();

    await user.clear(screen.getByLabelText('Confirm New Password'));
    await user.type(screen.getByLabelText('Confirm New Password'), 'NewPass@456');
    await user.click(screen.getByRole('button', { name: 'Update Password' }));

    await waitFor(() => {
      expect(authApi.changePasswordApi).toHaveBeenCalledWith({
        currentPassword: 'LeadFlow@123',
        newPassword: 'NewPass@456',
      });
      expect(screen.getByRole('alert')).toHaveTextContent('Password updated successfully.');
    });
  });
});
