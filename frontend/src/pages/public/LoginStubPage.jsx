import { Link } from 'react-router-dom';

export default function LoginStubPage() {
  return (
    <div className="lf-card" style={{ maxWidth: '480px', margin: '2rem auto' }}>
      <h1 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Employee Sign In</h1>
      <p style={{ color: 'var(--text-muted)' }}>
        Authentication and role-aware login will be connected in EPIC 2 (LF-201 / LF-203).
      </p>
      <Link to="/" className="lf-btn lf-btn-secondary">
        Back to Home
      </Link>
    </div>
  );
}
