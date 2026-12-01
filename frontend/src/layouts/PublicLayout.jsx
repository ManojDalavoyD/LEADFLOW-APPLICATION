import { Link, Outlet } from 'react-router-dom';

export default function PublicLayout() {
  return (
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <header className="lf-public-header">
        <div className="lf-public-header-inner">
          <Link to="/" style={{ fontSize: '1.2rem', fontWeight: 700, textDecoration: 'none' }}>
            LeadFlow Insurance
          </Link>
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
