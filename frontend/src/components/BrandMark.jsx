import { Link } from 'react-router-dom';

export default function BrandMark({ compact = false, light = false }) {
  return (
    <Link
      to="/"
      className={`lf-brand-lockup${compact ? ' lf-brand-lockup-compact' : ''}${light ? ' lf-brand-lockup-light' : ''}`}
      aria-label="LeadFlow Insurance home"
    >
      <svg className="lf-brand-symbol" viewBox="0 0 40 40" role="img" aria-hidden="true">
        <rect x="1" y="1" width="38" height="38" rx="12" />
        <path d="M11 13h7v14h-7zM22 13h7v5h-7zM22 22h7v5h-7z" />
        <path d="M18 20h4" className="lf-brand-symbol-link" />
      </svg>
      <span className="lf-brand-copy">
        <strong>LeadFlow</strong>
        {!compact && <small>INSURANCE PLATFORM</small>}
      </span>
    </Link>
  );
}
