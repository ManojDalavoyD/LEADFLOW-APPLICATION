import { Outlet, useNavigate } from 'react-router-dom';
import Header from '../components/Header';
import Sidebar from '../components/Sidebar';
import { useAuth } from '../hooks/useAuth';
import { ROLE_NAV_ITEMS } from '../utils/roleNavigation';

export default function AppLayout({ title = 'LeadFlow CRM', navItems }) {
  const { user, clearSession } = useAuth();
  const navigate = useNavigate();

  const effectiveNavItems = navItems ?? ROLE_NAV_ITEMS[user?.role] ?? [];

  const handleLogout = () => {
    clearSession();
    navigate('/login', { replace: true });
  };

  return (
    <div className="lf-shell">
      <Sidebar navItems={effectiveNavItems} />
      <div className="lf-main-column">
        <Header title={title} user={user} onLogout={handleLogout} />
        <main className="lf-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
