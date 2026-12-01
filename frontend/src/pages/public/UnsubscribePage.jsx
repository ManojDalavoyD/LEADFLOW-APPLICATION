import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { unsubscribeApi } from '../../api/publicCampaignApi';
import AlertBanner from '../../components/AlertBanner';
import { getErrorMessage } from '../../utils/errorFormatter';

export default function UnsubscribePage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';

  const [status, setStatus] = useState(token ? 'ready' : 'error'); // 'ready' | 'submitting' | 'done' | 'error'
  const [message, setMessage] = useState(
    token ? '' : 'This unsubscribe link is missing a valid token.'
  );

  const handleConfirm = async () => {
    setStatus('submitting');
    setMessage('');
    try {
      const result = await unsubscribeApi(token);
      setMessage(result?.message || 'You have been unsubscribed from future campaign emails.');
      setStatus('done');
    } catch (err) {
      setMessage(getErrorMessage(err, 'Unable to process unsubscribe request. The link may have expired or already been used.'));
      setStatus('error');
    }
  };

  return (
    <section className="lf-card" aria-label="Unsubscribe Confirmation">
      <h1 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Email Preferences</h1>

      {status === 'ready' && (
        <>
          <p style={{ color: 'var(--text-muted)' }}>
            Confirm below to unsubscribe from future LeadFlow Insurance campaign emails for this invitation.
          </p>
          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <button type="button" className="lf-btn lf-btn-danger" onClick={handleConfirm}>
              Confirm Unsubscribe
            </button>
            <Link to="/" className="lf-btn lf-btn-secondary">
              Cancel
            </Link>
          </div>
        </>
      )}

      {status === 'submitting' && (
        <p style={{ color: 'var(--text-muted)' }}>Processing your unsubscribe request...</p>
      )}

      {status === 'done' && (
        <>
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant="success" message={message} />
          </div>
          <Link to="/" className="lf-btn lf-btn-secondary">
            Return to Home
          </Link>
        </>
      )}

      {status === 'error' && (
        <>
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant="error" message={message} />
          </div>
          <Link to="/" className="lf-btn lf-btn-secondary">
            Return to Home
          </Link>
        </>
      )}
    </section>
  );
}
