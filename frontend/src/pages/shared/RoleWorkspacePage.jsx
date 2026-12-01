import StatusBadge from '../../components/StatusBadge';
import { useAuth } from '../../hooks/useAuth';

export default function RoleWorkspacePage({ heading, summary }) {
  const { user } = useAuth();

  return (
    <section className="lf-card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
        <h2 style={{ margin: 0, color: 'var(--brand-navy)' }}>{heading}</h2>
        <StatusBadge variant="info">{user?.role}</StatusBadge>
      </div>
      <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
        Welcome, <strong>{user?.fullName}</strong>. {summary}
      </p>
    </section>
  );
}
