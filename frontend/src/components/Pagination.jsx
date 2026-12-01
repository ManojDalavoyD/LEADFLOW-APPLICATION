export default function Pagination({ page = 0, totalPages = 0, onPageChange }) {
  if (totalPages <= 1) {
    return null;
  }

  return (
    <div style={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: '0.75rem', marginTop: '1rem' }}>
      <button
        type="button"
        className="lf-btn lf-btn-secondary"
        disabled={page <= 0}
        onClick={() => onPageChange(page - 1)}
      >
        Previous
      </button>
      <span style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>
        Page {page + 1} of {totalPages}
      </span>
      <button
        type="button"
        className="lf-btn lf-btn-secondary"
        disabled={page + 1 >= totalPages}
        onClick={() => onPageChange(page + 1)}
      >
        Next
      </button>
    </div>
  );
}
