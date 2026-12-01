import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="lf-card" style={{ maxWidth: '520px', margin: '2rem auto' }}>
      <h1 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Page Not Found</h1>
      <p style={{ color: 'var(--text-muted)' }}>
        The page you requested could not be found.
      </p>
      <Link to="/" className="lf-btn lf-btn-primary">
        Return Home
      </Link>
    </div>
  );
}
