import { Link, Outlet } from 'react-router-dom';
import BrandMark from '../components/BrandMark';

export default function PublicLayout() {
  return (
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <header className="lf-public-header">
        <div className="lf-public-header-inner">
          <BrandMark light />
          <nav style={{ display: 'flex', gap: '1.25rem', alignItems: 'center' }}>
            <Link to="/">Home</Link>
            <Link to="/login" className="lf-btn lf-btn-secondary" style={{ color: 'var(--brand-navy)' }}>
              Staff Login
            </Link>
          </nav>
        </div>
      </header>
      <main className="lf-content" style={{ flex: 1 }}>
        <Outlet />
      </main>
    </div>
  );
}
