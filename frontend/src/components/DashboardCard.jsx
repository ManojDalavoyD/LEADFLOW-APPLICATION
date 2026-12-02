export default function DashboardCard({ title, value, subtitle }) {
  return (
    <div
      className="lf-card"
      style={{
        display: 'grid',
        gap: '0.35rem',
        padding: '1rem 1.25rem',
      }}
    >
      <div style={{ fontSize: '0.85rem', fontWeight: 600, color: 'var(--text-muted)' }}>
        {title}
      </div>
      <div style={{ fontSize: '1.75rem', fontWeight: 700, color: 'var(--brand-navy)' }}>
        {value ?? 0}
      </div>
      {subtitle && (
        <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>{subtitle}</div>
      )}
    </div>
  );
}
