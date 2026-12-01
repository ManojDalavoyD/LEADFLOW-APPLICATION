import { Outlet } from 'react-router-dom';
import Sidebar from '../components/Sidebar';
import Header from '../components/Header';
import { useAuth } from '../hooks/useAuth';

export default function AppLayout({ title, navItems = [] }) {
  const { user, clearSession } = useAuth();

  return (
    <div className="lf-shell">
      <Sidebar navItems={navItems} />
      <div className="lf-main-column">
        <Header title={title} user={user} onLogout={clearSession} />
        <main className="lf-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
