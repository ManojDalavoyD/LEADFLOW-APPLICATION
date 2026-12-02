import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import AppLayout from '../layouts/AppLayout';
import AppRouter from './AppRouter';
import * as authApi from '../api/authApi';

vi.mock('../api/authApi', () => ({
  loginApi: vi.fn(),
  fetchCurrentUserApi: vi.fn(),
  changePasswordApi: vi.fn(),
}));

vi.mock('../api/healthApi', () => ({
  fetchBackendHealth: vi.fn().mockResolvedValue({ status: 'UP' }),
}));

describe('AppRouter and ProtectedRoute', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('redirects unauthenticated protected route access to /login', async () => {
    render(
      <MemoryRouter initialEntries={['/admin']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Employee Sign In')).toBeInTheDocument();
  });

  it('redirects authenticated user away from unauthorized role route', async () => {
    window.sessionStorage.setItem('leadflow_session_token', 'agent-jwt');
    authApi.fetchCurrentUserApi.mockResolvedValueOnce({
      id: 5,
      fullName: 'Agent One',
      email: 'agent1@leadflow.local',
      role: 'SALES_AGENT',
      active: true,
    });

    render(
      <MemoryRouter initialEntries={['/admin']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Sales Agent Workspace')).toBeInTheDocument();
  });

  it('renders 404 page and CRM AppLayout with Navy Sidebar and Header', () => {
    render(
      <MemoryRouter initialEntries={['/unknown-route']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(screen.getByText('Page Not Found')).toBeInTheDocument();

    render(
      <MemoryRouter initialEntries={['/admin']}>
        <AuthProvider>
          <Routes>
            <Route
              element={
                <AppLayout
                  title="Admin Console"
                  navItems={[{ to: '/admin', label: 'Dashboard' }]}
                />
              }
            >
              <Route path="/admin" element={<div>Admin Body</div>} />
            </Route>
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(screen.getAllByRole('link', { name: 'LeadFlow Insurance home' }).length).toBeGreaterThan(0);
    expect(screen.getByText('Admin Console')).toBeInTheDocument();
    expect(screen.getByText('Dashboard')).toHaveClass('active');
    expect(screen.getByText('Admin Body')).toBeInTheDocument();
  });
});
