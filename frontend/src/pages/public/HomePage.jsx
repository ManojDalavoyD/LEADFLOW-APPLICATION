import { useEffect, useState } from 'react';
import { fetchBackendHealth } from '../../api/healthApi';
import { API_BASE_URL } from '../../api/httpClient';
import { getErrorMessage } from '../../utils/errorFormatter';
import StatusBadge from '../../components/StatusBadge';
import LoadingSpinner from '../../components/LoadingSpinner';
import AlertBanner from '../../components/AlertBanner';

export default function HomePage() {
  const [status, setStatus] = useState('loading');
  const [healthData, setHealthData] = useState(null);
  const [errorMessage, setErrorMessage] = useState('');

  const checkHealth = async () => {
    setStatus('loading');
    setErrorMessage('');
    try {
      const data = await fetchBackendHealth();
      setHealthData(data);
      setStatus(data?.status === 'UP' ? 'up' : 'degraded');
    } catch (err) {
      setHealthData(null);
      setStatus('error');
      setErrorMessage(getErrorMessage(err, 'Unable to reach backend health endpoint.'));
    }
  };

  useEffect(() => {
    checkHealth();
  }, []);

  return (
    <div className="lf-grid" style={{ gap: '1.5rem' }}>
      <section className="lf-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div>
            <h1 style={{ margin: '0 0 0.4rem', color: 'var(--brand-navy)' }}>
              LeadFlow Insurance Platform
            </h1>
            <p style={{ margin: 0, color: 'var(--text-muted)' }}>
              Campaign management, verified customer acquisition, quoting, and underwriting workflow.
            </p>
          </div>
          <StatusBadge variant="info">Frontend Ready (Port 5173)</StatusBadge>
        </div>
      </section>

      <section className="lf-grid lf-grid-3">
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>Health Insurance</h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Annual sum insured plans with transparent campaign and quote tracking.
          </p>
        </article>
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>Motor Insurance</h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Insured Declared Value (IDV) coverage options and rapid agent follow-ups.
          </p>
        </article>
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>Life Insurance</h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Sum assured protection reviewed through structured underwriting rules.
          </p>
        </article>
      </section>

      <section className="lf-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '0.75rem' }}>
          <h2 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
            Backend Connectivity Check
          </h2>
          <button type="button" className="lf-btn lf-btn-primary" onClick={checkHealth} disabled={status === 'loading'}>
            Refresh Health
          </button>
        </div>
        <p style={{ marginTop: 0, fontSize: '0.88rem', color: 'var(--text-muted)' }}>
          Target API: <code>{API_BASE_URL}/actuator/health</code>
        </p>

        {status === 'loading' && <LoadingSpinner label="Checking backend health..." />}
        {status === 'up' && (
          <AlertBanner
            variant="success"
            message={`Backend status: ${healthData?.status || 'UP'}`}
          />
        )}
        {status === 'degraded' && (
          <AlertBanner
            variant="info"
            message={`Backend responded with status: ${healthData?.status || 'UNKNOWN'}`}
          />
        )}
        {status === 'error' && <AlertBanner variant="error" message={errorMessage} />}
      </section>
    </div>
  );
}
