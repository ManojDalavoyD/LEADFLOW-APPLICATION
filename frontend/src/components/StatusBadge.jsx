export default function StatusBadge({ variant = 'neutral', children }) {
  return <span className={`lf-badge lf-badge-${variant}`}>{children}</span>;
}
