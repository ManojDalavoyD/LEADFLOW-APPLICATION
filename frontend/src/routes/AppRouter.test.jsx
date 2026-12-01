import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import AppLayout from '../layouts/AppLayout';
import AppRouter from './AppRouter';

describe('AppRouter and AppLayout', () => {
  it('renders login stub and 404 fallback routes', () => {
    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(screen.getByText('Employee Sign In')).toBeInTheDocument();

    render(
      <MemoryRouter initialEntries={['/unknown-route']}>
        <AuthProvider>
          <AppRouter />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(screen.getByText('Page Not Found')).toBeInTheDocument();
  });

  it('renders CRM AppLayout with Navy Sidebar and Header', () => {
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

    expect(screen.getByText('LeadFlow CRM')).toBeInTheDocument();
    expect(screen.getByText('Admin Console')).toBeInTheDocument();
    expect(screen.getByText('Dashboard')).toHaveClass('active');
    expect(screen.getByText('Admin Body')).toBeInTheDocument();
  });
});
