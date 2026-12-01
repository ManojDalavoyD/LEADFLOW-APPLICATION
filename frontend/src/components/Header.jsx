import StatusBadge from './StatusBadge';

export default function Header({ title = 'LeadFlow', user, onLogout }) {
  return (
    <header className="lf-header">
      <div>
        <h1 style={{ margin: 0, fontSize: '1.15rem', color: 'var(--brand-navy)' }}>{title}</h1>
      </div>
      <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
        {user ? (
          <>
            <span style={{ fontSize: '0.9rem', fontWeight: 600 }}>{user.fullName}</span>
            <StatusBadge variant="info">{user.role}</StatusBadge>
            {onLogout && (
              <button type="button" className="lf-btn lf-btn-secondary" onClick={onLogout}>
                Sign out
              </button>
            )}
          </>
        ) : (
          <StatusBadge variant="neutral">Guest</StatusBadge>
        )}
      </div>
    </header>
  );
}
