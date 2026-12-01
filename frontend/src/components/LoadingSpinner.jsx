export default function LoadingSpinner({ label = 'Loading...' }) {
  return (
    <div role="status" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.5rem' }}>
      <span className="lf-spinner" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}
